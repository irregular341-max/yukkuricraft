package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

// Which parts of the world a Yukkuri has already been to. The world is cut into square cells, and a cell is
// marked with the time it was last visited. Looking for food, a Yukkuri heads for the nearest unexplored cell
// that borders ground it already knows (the frontier), so it spreads out instead of checking the same places
// again. A cell counts as unexplored again after a while, since food can grow back or a farm can be planted.
public final class ExploredMap {
    public static final int CELL = 12;          // blocks per side
    private static final int MAX_CELLS = 256;
    private static final int STRIKES_TO_FORSAKE = 3; // this many failures in one area and it is never gone back to
    private static final int MAX_STRIKE_CELLS = 1024;

    private final Map<Long, Long> visited = new HashMap<>(); // cell -> game time of the last visit
    // Cells it tried to get to and couldn't (walled off, across water...): cell -> game time it gave up. They aren't
    // explored, so they don't open up the cells behind them either. They're skipped until they've expired.
    private final Map<Long, Long> blocked = new HashMap<>();

    // Failures per cell: couldn't get there, or went and looked and found nothing. Unlike the other memories these
    // never expire, because enough of them make a cell "forsaken": somewhere it never explores again.
    private final Map<Long, Integer> strikes = new HashMap<>();
    private final Set<Long> forsaken = new HashSet<>();

    public static int cellOf(int coordinate) {
        return Math.floorDiv(coordinate, CELL);
    }

    private static long key(int cellX, int cellZ) {
        return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL);
    }

    private static long keyOf(BlockPos pos) {
        return key(cellOf(pos.getX()), cellOf(pos.getZ()));
    }

    public int size() {
        return visited.size();
    }

    public void clear() {
        visited.clear();
        blocked.clear();
        strikes.clear();
        forsaken.clear();
    }

    public int forsakenCount() {
        return forsaken.size();
    }

    public boolean isForsaken(int cellX, int cellZ) {
        return forsaken.contains(key(cellX, cellZ));
    }

    // One more failure in this area. After STRIKES_TO_FORSAKE of them it is given up on for good.
    public void addStrike(BlockPos pos) {
        long key = keyOf(pos);
        if (strikes.merge(key, 1, Integer::sum) >= STRIKES_TO_FORSAKE) {
            forsaken.add(key);
        }
        while (strikes.size() > MAX_STRIKE_CELLS) {
            Long drop = null;
            for (Long candidate : strikes.keySet()) {
                if (!forsaken.contains(candidate)) {
                    drop = candidate;
                    break;
                }
            }
            if (drop == null) {
                break;
            }
            strikes.remove(drop);
        }
    }

    // Gives up on this area for good, straight away
    public void forsake(BlockPos pos) {
        long key = keyOf(pos);
        strikes.put(key, STRIKES_TO_FORSAKE);
        forsaken.add(key);
    }

    // Food turned up here after all: whatever was held against the area is forgiven
    public void clearStrikes(BlockPos pos) {
        long key = keyOf(pos);
        strikes.remove(key);
        forsaken.remove(key);
    }

    // The way in has been opened (it dug there): the area is no longer written off
    public void unblock(BlockPos pos) {
        blocked.remove(keyOf(pos));
        clearStrikes(pos);
    }

    public int blockedCount() {
        return blocked.size();
    }

    // It couldn't get to this area: write it off, without counting it as explored
    public void markBlocked(BlockPos pos, long now) {
        blocked.put(keyOf(pos), now);
        addStrike(pos);
        forgetOldest(blocked);
    }

    // Forgets the oldest entries once there are too many
    private static void forgetOldest(Map<Long, Long> times) {
        while (times.size() > MAX_CELLS) {
            long oldestKey = 0;
            long oldestTime = Long.MAX_VALUE;
            for (Map.Entry<Long, Long> entry : times.entrySet()) {
                if (entry.getValue() < oldestTime) {
                    oldestTime = entry.getValue();
                    oldestKey = entry.getKey();
                }
            }
            times.remove(oldestKey);
        }
    }

    // Throws away cells whose memory has run out: they count as unexplored (or reachable) again anyway
    public void pruneExpired(long now, long expiry, long blockedExpiry) {
        visited.values().removeIf(time -> now - time >= expiry);
        blocked.values().removeIf(time -> now - time >= blockedExpiry);
    }

    public boolean isBlocked(int cellX, int cellZ, long now, long expiry) {
        Long time = blocked.get(key(cellX, cellZ));
        return time != null && now - time < expiry;
    }

    public void markVisited(BlockPos pos, long now) {
        visited.put(keyOf(pos), now);
        forgetOldest(visited);
    }

    public boolean isExplored(int cellX, int cellZ, long now, long expiry) {
        Long time = visited.get(key(cellX, cellZ));
        return time != null && now - time < expiry;
    }

    public void mergeFrom(ExploredMap other) {
        for (Map.Entry<Long, Long> entry : other.visited.entrySet()) {
            visited.merge(entry.getKey(), entry.getValue(), Long::max);
        }
        for (Map.Entry<Long, Long> entry : other.blocked.entrySet()) {
            blocked.merge(entry.getKey(), entry.getValue(), Long::max);
        }
        for (Map.Entry<Long, Integer> entry : other.strikes.entrySet()) {
            strikes.merge(entry.getKey(), entry.getValue(), Math::max);
        }
        forsaken.addAll(other.forsaken);
        forgetOldest(visited);
        forgetOldest(blocked);
    }

    // Does an explored cell border this one (not counting diagonals)?
    private boolean touchesExplored(int cellX, int cellZ, long now, long expiry) {
        return isExplored(cellX + 1, cellZ, now, expiry) || isExplored(cellX - 1, cellZ, now, expiry)
                || isExplored(cellX, cellZ + 1, now, expiry) || isExplored(cellX, cellZ - 1, now, expiry);
    }

    // The centre of the best cell to explore next: unexplored, touching an explored one, within `radiusCells`
    // of `around`, and as close to `from` as possible (with a little randomness). Null if there isn't one.
    // `usable` lets the caller rule out cells (for example, ones in chunks that aren't loaded).
    @Nullable
    public BlockPos pickFrontier(BlockPos from, BlockPos around, long now, long expiry, long blockedExpiry, int radiusCells,
                                 RandomSource random, Predicate<BlockPos> usable) {
        int centerX = cellOf(around.getX());
        int centerZ = cellOf(around.getZ());
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;

        for (int dx = -radiusCells; dx <= radiusCells; dx++) {
            for (int dz = -radiusCells; dz <= radiusCells; dz++) {
                int cellX = centerX + dx;
                int cellZ = centerZ + dz;
                if (isExplored(cellX, cellZ, now, expiry) || isBlocked(cellX, cellZ, now, blockedExpiry)
                        || isForsaken(cellX, cellZ)) {
                    continue;
                }
                if (!touchesExplored(cellX, cellZ, now, expiry)) {
                    continue;
                }
                BlockPos center = new BlockPos(cellX * CELL + CELL / 2, from.getY(), cellZ * CELL + CELL / 2);
                if (!usable.test(center)) {
                    continue;
                }
                double score = Math.sqrt(center.distSqr(from)) + random.nextDouble() * CELL;
                if (score < bestScore) {
                    bestScore = score;
                    best = center;
                }
            }
        }
        return best;
    }

    // ---- saving ----

    public long[] saveKeys() {
        return visited.keySet().stream().mapToLong(Long::longValue).toArray();
    }

    public long[] saveTimes() {
        return visited.keySet().stream().mapToLong(visited::get).toArray();
    }

    public long[] saveBlockedKeys() {
        return blocked.keySet().stream().mapToLong(Long::longValue).toArray();
    }

    public long[] saveBlockedTimes() {
        return blocked.keySet().stream().mapToLong(blocked::get).toArray();
    }

    public void loadBlocked(long[] keys, long[] times) {
        blocked.clear();
        for (int i = 0; i < keys.length && i < times.length; i++) {
            blocked.put(keys[i], times[i]);
        }
    }

    public long[] saveForsaken() {
        return forsaken.stream().mapToLong(Long::longValue).toArray();
    }

    public long[] saveStrikeKeys() {
        return strikes.keySet().stream().mapToLong(Long::longValue).toArray();
    }

    public int[] saveStrikeCounts() {
        return strikes.keySet().stream().mapToInt(strikes::get).toArray();
    }

    public void loadStrikes(long[] forsakenKeys, long[] strikeKeys, int[] strikeCounts) {
        forsaken.clear();
        strikes.clear();
        for (long key : forsakenKeys) {
            forsaken.add(key);
        }
        for (int i = 0; i < strikeKeys.length && i < strikeCounts.length; i++) {
            strikes.put(strikeKeys[i], strikeCounts[i]);
        }
    }

    public void load(long[] keys, long[] times) {
        visited.clear();
        for (int i = 0; i < keys.length && i < times.length; i++) {
            visited.put(keys[i], times[i]);
        }
    }
}

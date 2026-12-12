package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

// Which parts of the world a Yukkuri has already been to. The world is cut into square cells, and a cell is
// marked with the time it was last visited. Looking for food, a Yukkuri heads for the nearest unexplored cell
// that borders ground it already knows (the frontier), so it spreads out instead of checking the same places
// again. A cell counts as unexplored again after a while, since food can grow back or a farm can be planted.
public final class ExploredMap {
    public static final int CELL = 12;          // blocks per side
    private static final int MAX_CELLS = 256;

    private final Map<Long, Long> visited = new HashMap<>(); // cell -> game time of the last visit
    // Cells it tried to get to and couldn't (walled off, across water...): cell -> game time it gave up. They aren't
    // explored, so they don't open up the cells behind them either. They're skipped until they've expired.
    private final Map<Long, Long> blocked = new HashMap<>();

    public static int cellOf(int coordinate) {
        return Math.floorDiv(coordinate, CELL);
    }

    private static long key(int cellX, int cellZ) {
        return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL);
    }

    public int size() {
        return visited.size();
    }

    public void clear() {
        visited.clear();
        blocked.clear();
    }

    public int blockedCount() {
        return blocked.size();
    }

    // It couldn't get to this area: write it off, without counting it as explored
    public void markBlocked(BlockPos pos, long now) {
        blocked.put(key(cellOf(pos.getX()), cellOf(pos.getZ())), now);
        while (blocked.size() > MAX_CELLS) {
            long oldestKey = 0;
            long oldestTime = Long.MAX_VALUE;
            for (Map.Entry<Long, Long> entry : blocked.entrySet()) {
                if (entry.getValue() < oldestTime) {
                    oldestTime = entry.getValue();
                    oldestKey = entry.getKey();
                }
            }
            blocked.remove(oldestKey);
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
        visited.put(key(cellOf(pos.getX()), cellOf(pos.getZ())), now);
        trim();
    }

    public boolean isExplored(int cellX, int cellZ, long now, long expiry) {
        Long time = visited.get(key(cellX, cellZ));
        return time != null && now - time < expiry;
    }

    // Forget the oldest visits once there are too many
    private void trim() {
        while (visited.size() > MAX_CELLS) {
            long oldestKey = 0;
            long oldestTime = Long.MAX_VALUE;
            for (Map.Entry<Long, Long> entry : visited.entrySet()) {
                if (entry.getValue() < oldestTime) {
                    oldestTime = entry.getValue();
                    oldestKey = entry.getKey();
                }
            }
            visited.remove(oldestKey);
        }
    }

    public void mergeFrom(ExploredMap other) {
        for (Map.Entry<Long, Long> entry : other.visited.entrySet()) {
            visited.merge(entry.getKey(), entry.getValue(), Long::max);
        }
        for (Map.Entry<Long, Long> entry : other.blocked.entrySet()) {
            blocked.merge(entry.getKey(), entry.getValue(), Long::max);
        }
        trim();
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
                if (isExplored(cellX, cellZ, now, expiry) || isBlocked(cellX, cellZ, now, blockedExpiry)) {
                    continue;
                }
                boolean touchesKnown = isExplored(cellX + 1, cellZ, now, expiry)
                        || isExplored(cellX - 1, cellZ, now, expiry)
                        || isExplored(cellX, cellZ + 1, now, expiry)
                        || isExplored(cellX, cellZ - 1, now, expiry);
                if (!touchesKnown) {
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

    public void load(long[] keys, long[] times) {
        visited.clear();
        for (int i = 0; i < keys.length && i < times.length; i++) {
            visited.put(keys[i], times[i]);
        }
    }
}

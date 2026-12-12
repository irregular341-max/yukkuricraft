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

    public static int cellOf(int coordinate) {
        return Math.floorDiv(coordinate, CELL);
    }

    private static long key(int cellX, int cellZ) {
        return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL);
    }

    private static int keyX(long key) {
        return (int) (key >> 32);
    }

    private static int keyZ(long key) {
        return (int) key;
    }

    public int size() {
        return visited.size();
    }

    public void clear() {
        visited.clear();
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
        trim();
    }

    // The centre of the best cell to explore next: unexplored, touching an explored one, within `radiusCells`
    // of `around`, and as close to `from` as possible (with a little randomness). Null if there isn't one.
    // `usable` lets the caller rule out cells (for example, ones in chunks that aren't loaded).
    @Nullable
    public BlockPos pickFrontier(BlockPos from, BlockPos around, long now, long expiry, int radiusCells,
                                 RandomSource random, Predicate<BlockPos> usable) {
        int centerX = cellOf(around.getX());
        int centerZ = cellOf(around.getZ());
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;

        for (int dx = -radiusCells; dx <= radiusCells; dx++) {
            for (int dz = -radiusCells; dz <= radiusCells; dz++) {
                int cellX = centerX + dx;
                int cellZ = centerZ + dz;
                if (isExplored(cellX, cellZ, now, expiry)) {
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

    public void load(long[] keys, long[] times) {
        visited.clear();
        for (int i = 0; i < keys.length && i < times.length; i++) {
            visited.put(keys[i], times[i]);
        }
    }
}

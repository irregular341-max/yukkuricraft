package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Rates how good a place is for a nest, by the faces around its room (see EasyPlace): the ideal is a snug room
// with one entrance, walled, roofed and floored with wooden planks. A perfect plank 2x1 tunnel scores 27 (+2 for a
// single entrance); each block that's a worse material or missing lowers it, and a slightly larger room (up to
// 3x3) scores a little higher than a small one.
//
// Each face is worth 3 for planks, 2 for any other built block, 1 for a natural block (dirt, stone, logs...)
// and 0 for nothing solid. A dirt burrow scores 9 plus bonuses.
//
// Yukkuri can dig an easy place into a hillside or down into flat ground (see burrowsAt). The cells they dig are
// chosen so the room keeps a single entrance, leaving out any cell that would open it up.
public final class NestQuality {
    public static final int OPENING_BONUS = 2;

    private NestQuality() {
    }

    // Natural terrain: worth less than anything a player built
    public static boolean isNatural(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.LOGS)
                || state.is(BlockTags.LEAVES)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY);
    }

    // How good a single wall, ceiling or floor block is
    public static int faceScore(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.isCollisionShapeFullBlock(level, pos)) {
            return 0; // open air, a plant, a slab...: not a wall
        }
        if (state.is(BlockTags.PLANKS)) {
            return 3;
        }
        return isNatural(state) ? 1 : 2;
    }

    // Can a Yukkuri walk through this cell?
    public static boolean isPassable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isCollisionShapeFullBlock(level, pos) && state.getFluidState().isEmpty();
    }

    // A room that could be dug from `spot` (open air to stand in): `cells` in the order they get dug, the nest block at
    // the back and `enter` the room cell just in front of it
    public record Burrow(BlockPos spot, List<BlockPos> cells, BlockPos nest, BlockPos enter, int score) {
    }

    // The sizes it may aim for (columns run from firstColumn, 0 being straight ahead): 2x1, 1x3, 2x2 either way, 3x3.
    private record Shape(int width, int depth, int firstColumn) {
    }

    private static final Shape[] BURROW_SHAPES = {
            new Shape(1, 2, 0), new Shape(1, 3, 0), new Shape(2, 2, 0), new Shape(2, 2, -1), new Shape(3, 3, -1)};

    // Adds every burrow that can be dug from this spot. There are two ways:
    //  - into a hillside: the room starts right in front of the spot, at the same height;
    //  - down into the ground: a one-block ramp step in front of the spot, and the room one level lower, so the
    //    ground above it is the roof. This works on flat land.
    // The room doesn't have to be a whole rectangle: a cell is skipped if digging it would open the room to a
    // second way in (a gap in the wall, a hole above the wall), so a 3x3 with one bad wall becomes a 3x3 minus a
    // corner. Either way the spot is its only entrance.
    public static void burrowsAt(Level level, BlockPos spot, List<Burrow> out) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos front = spot.relative(dir);
            if (level.getBlockState(front).is(BlockTags.DIRT)) {
                planBurrows(level, spot, dir, false, out);
            } else if (isPassable(level, front) && level.getBlockState(front.below()).is(BlockTags.DIRT)) {
                planBurrows(level, spot, dir, true, out);
            }
        }
    }

    private static void planBurrows(Level level, BlockPos spot, Direction dir, boolean down, List<Burrow> out) {
        Direction right = dir.getClockWise();
        BlockPos base = down ? spot.below(2) : spot;       // the height of the room
        int firstRow = down ? 2 : 1;                        // rows run away from the spot
        BlockPos wall = down ? base.relative(dir) : spot;   // the one neighbour of the room allowed to be open
        BlockPos ramp = down ? spot.relative(dir).below() : null;

        // Which cells of the 3x3 block ahead can be dug without opening up a second way in. [row][column + 1]
        boolean[][] ok = new boolean[3][3];
        for (int row = 0; row < 3; row++) {
            for (int gridColumn = 0; gridColumn < 3; gridColumn++) {
                ok[row][gridColumn] = canDig(level, cellAt(base, dir, right, firstRow + row, gridColumn - 1), wall);
            }
        }
        if (!ok[0][1]) {
            return; // the first cell, straight ahead, is the way in
        }

        for (Shape shape : BURROW_SHAPES) {
            // Cells of this shape that join up with the first one, nearest first
            int[][] depthOf = new int[3][3];
            for (int[] line : depthOf) {
                Arrays.fill(line, -1);
            }
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            List<int[]> reached = new ArrayList<>();
            depthOf[0][1] = 0;
            queue.add(new int[]{0, 1});
            while (!queue.isEmpty()) {
                int[] at = queue.poll();
                reached.add(at);
                for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int row = at[0] + step[0];
                    int gridColumn = at[1] + step[1];
                    int column = gridColumn - 1;
                    if (row < 0 || row >= shape.depth() || column < shape.firstColumn()
                            || column >= shape.firstColumn() + shape.width() || depthOf[row][gridColumn] >= 0
                            || !ok[row][gridColumn]) {
                        continue;
                    }
                    depthOf[row][gridColumn] = depthOf[at[0]][at[1]] + 1;
                    queue.add(new int[]{row, gridColumn});
                }
            }
            if (reached.size() < 2) {
                continue;
            }

            // The nest goes in the cell furthest in (nearest the middle of the back if there's a choice),
            // and the Yukkuri stands in the cell before it to place it
            int[] back = reached.getFirst();
            for (int[] cell : reached) {
                int deeper = Integer.compare(depthOf[cell[0]][cell[1]], depthOf[back[0]][back[1]]);
                if (deeper > 0 || (deeper == 0 && Math.abs(cell[1] - 1) < Math.abs(back[1] - 1))) {
                    back = cell;
                }
            }
            int[] before = back;
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int row = back[0] + step[0];
                int gridColumn = back[1] + step[1];
                if (row >= 0 && row < 3 && gridColumn >= 0 && gridColumn < 3
                        && depthOf[row][gridColumn] == depthOf[back[0]][back[1]] - 1) {
                    before = new int[]{row, gridColumn};
                    break;
                }
            }

            List<BlockPos> room = new ArrayList<>();
            for (int[] cell : reached) {
                room.add(cellAt(base, dir, right, firstRow + cell[0], cell[1] - 1));
            }
            List<BlockPos> dig = new ArrayList<>();
            if (ramp != null) {
                dig.add(ramp); // the step down comes first
            }
            dig.addAll(room);
            int score = EasyPlace.score(level, room, wall, true) + OPENING_BONUS;
            out.add(new Burrow(spot.immutable(), dig, cellAt(base, dir, right, firstRow + back[0], back[1] - 1),
                    cellAt(base, dir, right, firstRow + before[0], before[1] - 1), score));
        }
    }

    private static BlockPos cellAt(BlockPos base, Direction dir, Direction right, int row, int column) {
        return base.relative(dir, row).relative(right, column);
    }

    // Can this cell be dug into a room? It must be dirt with a sturdy roof (not sand or gravel that would fall in)
    // and floor, and every side must be a solid block with solid above it, so digging it opens nothing up.
    // Only `wall`, the way in, may be open (or a ramp step above it).
    private static boolean canDig(Level level, BlockPos cell, BlockPos wall) {
        if (!level.getBlockState(cell).is(BlockTags.DIRT)
                || !isSturdy(level, cell.above(), Direction.DOWN)
                || level.getBlockState(cell.above()).getBlock() instanceof FallingBlock
                || !isSturdy(level, cell.below(), Direction.UP)) {
            return false;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = cell.relative(side);
            if (!next.equals(wall) && (faceScore(level, next) == 0 || faceScore(level, next.above()) == 0)) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted") // callers all ask "is it missing?"
    public static boolean isSturdy(Level level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face);
    }

    // How good the room around this nest is, 0 if it isn't one
    public static int bestScore(Level level, BlockPos nest) {
        return EasyPlace.find(level, nest).score();
    }
}

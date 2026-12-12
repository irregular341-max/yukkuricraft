package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

// Rates how good a place is for a nest. The ideal is a 2-block tunnel: the nest at the back, one block in
// from the entrance, with the back wall, both side walls, ceiling and floor all made of wooden planks.
//
//   top view          score contributed by:
//   # # # #           nest cell:     back wall, left wall, right wall, ceiling, floor   (5 faces)
//   # N E .  <- open  entrance cell: left wall, right wall, ceiling, floor              (4 faces)
//   # # # #
//
// Each face is worth 3 for planks, 2 for any other built block, 1 for a natural block (dirt, stone, logs...)
// and 0 for nothing solid. A perfect plank tunnel scores 27 (+2 for a clear opening); a dirt burrow scores 9.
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

    // Score for a nest cell with its opening facing `outward`. The entrance is the cell just outside it.
    // Returns -1 if the entrance can't be walked through. Pass assumeDug = true when scoring a burrow that
    // hasn't been dug yet, so the two cells that will become air are ignored.
    public static int score(Level level, BlockPos nest, Direction outward, boolean assumeDug) {
        Direction left = outward.getCounterClockWise();
        Direction right = outward.getClockWise();
        BlockPos entrance = nest.relative(outward);

        if (!assumeDug && !isPassable(level, entrance)) {
            return -1;
        }

        int score = faceScore(level, nest.relative(outward.getOpposite())) // back wall
                + faceScore(level, nest.relative(left))
                + faceScore(level, nest.relative(right))
                + faceScore(level, nest.above())
                + faceScore(level, nest.below())
                + faceScore(level, entrance.relative(left))
                + faceScore(level, entrance.relative(right))
                + faceScore(level, entrance.above())
                + faceScore(level, entrance.below());

        // The "one block opening": open space just outside the entrance
        if (!assumeDug && isPassable(level, entrance.relative(outward))) {
            score += OPENING_BONUS;
        }
        return score;
    }

    // Both blocks must be dirt, with a solid roof above and solid floor below, so a finished burrow is
    // covered from rain and the Yukkuri can walk in.
    public static boolean canDigBurrow(Level level, BlockPos first, BlockPos second) {
        return level.getBlockState(first).is(BlockTags.DIRT) && level.getBlockState(second).is(BlockTags.DIRT)
                && isSturdy(level, first.above(), Direction.DOWN)
                && isSturdy(level, second.above(), Direction.DOWN)
                && isSturdy(level, first.below(), Direction.UP)
                && isSturdy(level, second.below(), Direction.UP);
    }

    public static boolean isSturdy(Level level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face);
    }

    // Best score over the four directions the opening could face, or 0 if none works
    public static int bestScore(Level level, BlockPos nest) {
        int best = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            best = Math.max(best, score(level, nest, dir, false));
        }
        return best;
    }
}

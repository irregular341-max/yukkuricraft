package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// Works out where a Yukkuri can tunnel to get past something in its way (a wall, a fence, a raised bank of earth) to
// reach food it can see or to get back home. The rules:
//  - at most MAX_DIG blocks are dug, in a straight line
//  - only dirt-type blocks (dirt, grass, farmland, paths...) can be dug
//  - only in front of it, at its own level, or under it, one level down. Never above it, so a Yukkuri can't dig its
//    way out of a deep hole: the tunnel always comes out at the level it started from.
public final class DigPlanner {
    public static final int MAX_DIG = 3;
    private static final int MAX_SPAN = 6;     // how far along a line it looks for the way out
    private static final int MAX_SIDEWAYS = 2; // the goal may be this far off to the side of the line

    private DigPlanner() {
    }

    // The blocks to dig out, in order, and the open spot the tunnel comes out at
    public record Plan(List<BlockPos> cells, BlockPos exit) {
    }

    // Dirt, grass, podzol, mud..., plus farmland and dirt paths
    @SuppressWarnings("BooleanMethodIsAlwaysInverted") // callers all ask "can't it be dug?"
    public static boolean isDiggable(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH);
    }

    // The best tunnel from `from` (where it stands) toward `goal`, or null if there isn't one that gets closer
    @Nullable
    public static Plan plan(Level level, BlockPos from, BlockPos goal) {
        double startDistance = from.distSqr(goal);
        Plan best = null;
        double bestScore = Double.MAX_VALUE;

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int toGoalX = goal.getX() - from.getX();
            int toGoalZ = goal.getZ() - from.getZ();
            int ahead = toGoalX * dir.getStepX() + toGoalZ * dir.getStepZ();
            int sideways = Math.abs(toGoalX * dir.getStepZ() - toGoalZ * dir.getStepX());
            if (ahead <= 0 || sideways > MAX_SIDEWAYS) {
                continue; // that way leads away from the goal
            }
            for (int drop = 0; drop <= 1; drop++) { // 0: straight ahead, 1: under it, one level down
                List<BlockPos> dug = new ArrayList<>();
                for (int step = 1; step <= MAX_SPAN; step++) {
                    BlockPos cell = from.relative(dir, step).below(drop);
                    if (!level.isLoaded(cell)) {
                        break;
                    }
                    if (!isOpen(level, cell)) { // (a cell that is already open needs no digging)
                        if (dug.size() >= MAX_DIG || !isDiggable(level.getBlockState(cell)) || nextToLiquid(level, cell)) {
                            break; // stone, a fence post, water, or too many blocks: no way through
                        }
                        dug.add(cell.immutable());
                    }
                    BlockPos exit = from.relative(dir, step + 1);
                    if (dug.isEmpty() || !isOpen(level, exit)
                            || !level.getBlockState(exit.below()).isFaceSturdy(level, exit.below(), Direction.UP)) {
                        continue;
                    }
                    double distance = exit.distSqr(goal);
                    double score = distance + 4.0 * dug.size();
                    if (distance < startDistance - 1.0 && score < bestScore) {
                        bestScore = score;
                        best = new Plan(new ArrayList<>(dug), exit.immutable());
                    }
                }
            }
        }
        return best;
    }

    // Nothing there to bump into or swim in (a fence counts as something, though it isn't a full block)
    @SuppressWarnings("BooleanMethodIsAlwaysInverted") // callers all ask "is it blocked?"
    private static boolean isOpen(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    // Digging beside water would let it flood in
    private static boolean nextToLiquid(Level level, BlockPos pos) {
        if (!level.getFluidState(pos.above()).isEmpty()) {
            return true;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (!level.getFluidState(pos.relative(dir)).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}

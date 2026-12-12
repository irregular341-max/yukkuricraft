package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import yukkuricraft.entity.DigPlanner;
import yukkuricraft.entity.YukkuriEntity;

// Digging one block takes a Yukkuri time (TICKS_PER_BLOCK, with cracks showing in the block as it goes) and hunger
// (see YukkuriEntity.tireFromDigging). Every goal that digs does it through this, so the cost is the same everywhere.
@SuppressWarnings("resource") // Level needs no closing
final class DigWork {
    static final int TICKS_PER_BLOCK = 30;

    private final YukkuriEntity mob;
    private int progress;

    DigWork(YukkuriEntity mob) {
        this.mob = mob;
    }

    // Call every tick while digging this block. True once it has been dug out (or there is nothing left to dig there).
    boolean dig(BlockPos cell) {
        Level level = mob.level();
        if (!DigPlanner.isDiggable(level.getBlockState(cell))) {
            progress = 0;
            return true;
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5);
        progress++;
        level.destroyBlockProgress(mob.getId(), cell, Math.min(9, progress * 10 / TICKS_PER_BLOCK));
        if (progress < TICKS_PER_BLOCK) {
            return false;
        }
        progress = 0;
        level.destroyBlock(cell, false, mob); // dug out, nothing drops
        level.destroyBlockProgress(mob.getId(), cell, -1);
        mob.tireFromDigging();
        return true;
    }

    // Stops partway: the cracks go away and the next block starts from scratch
    void cancel(BlockPos cell) {
        if (progress > 0) {
            mob.level().destroyBlockProgress(mob.getId(), cell, -1);
        }
        progress = 0;
    }
}

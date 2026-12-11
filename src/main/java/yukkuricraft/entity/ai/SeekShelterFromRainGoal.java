package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// When rain is falling on the mob, find a nearby spot with something overhead and go there.
public class SeekShelterFromRainGoal extends Goal {
    private static final int SEARCH_RADIUS = 12;
    private static final int SEARCH_ATTEMPTS = 20;

    private final YukkuriEntity mob;
    private final double speed;
    private Path path;

    public SeekShelterFromRainGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        Level level = mob.level();
        if (!mob.isInRain()) {
            return false;
        }
        this.path = findShelterPath(level);
        return this.path != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        mob.getNavigation().moveTo(this.path, this.speed);
    }

    @Override
    public void stop() {
        this.path = null;
    }

    // Try random nearby spots; keep the first one that's covered, standable, and reachable.
    private Path findShelterPath(Level level) {
        RandomSource random = mob.getRandom();
        BlockPos origin = mob.blockPosition();

        for (int i = 0; i < SEARCH_ATTEMPTS; i++) {
            BlockPos pos = origin.offset(
                    random.nextInt(SEARCH_RADIUS * 2 + 1) - SEARCH_RADIUS,
                    random.nextInt(7) - 3,
                    random.nextInt(SEARCH_RADIUS * 2 + 1) - SEARCH_RADIUS);

            boolean covered = !YukkuriEntity.isRainingAt(level, pos);
            boolean standable = level.getBlockState(pos).isAir()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);

            if (covered && standable) {
                Path candidate = mob.getNavigation().createPath(pos, 0);
                if (candidate != null && candidate.canReach()) {
                    return candidate;
                }
            }
        }
        return null;
    }
}

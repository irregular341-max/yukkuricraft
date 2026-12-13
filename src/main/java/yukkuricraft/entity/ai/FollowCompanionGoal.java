package yukkuricraft.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// A pair that formed in the wilderness, before they have a nest: the one that isn't building the nest (see
// BuildNestGoal) stays with the one that is, so the two are together when the nest is ready.
public class FollowCompanionGoal extends Goal {
    private static final double START_DISTANCE_SQR = 36.0; // 6 blocks
    private static final double STOP_DISTANCE_SQR = 6.25;  // 2.5 blocks

    private final YukkuriEntity mob;
    private final double speed;
    private YukkuriEntity companion;
    private int repathDelay;

    public FollowCompanionGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.isBaby() || mob.hasNest() || !mob.waitsForCompanionToBuild() || mob.shouldStayHome()) {
            return false;
        }
        companion = mob.getCompanion();
        return companion != null && mob.distanceToSqr(companion) > START_DISTANCE_SQR;
    }

    @Override
    public boolean canContinueToUse() {
        return companion != null && companion.isAlive() && !mob.hasNest() && !mob.shouldStayHome()
                && mob.distanceToSqr(companion) > STOP_DISTANCE_SQR;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        companion = null;
    }

    @Override
    public void tick() {
        if (--repathDelay <= 0) {
            repathDelay = 10;
            mob.getNavigation().moveTo(companion, speed);
        }
    }
}

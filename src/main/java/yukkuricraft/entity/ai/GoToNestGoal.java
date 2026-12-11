package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// A Yukkuri that is ready to breed heads for its nest, so partners meet there.
public class GoToNestGoal extends Goal {
    private static final double ARRIVE_DISTANCE_SQR = 9.0; // 3 blocks, squared

    private final YukkuriEntity mob;
    private final double speed;
    private int repathDelay;

    public GoToNestGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    private boolean farFromNest() {
        BlockPos nest = mob.getNestPos();
        return nest != null && mob.distanceToSqr(Vec3.atCenterOf(nest)) > ARRIVE_DISTANCE_SQR;
    }

    @Override
    public boolean canUse() {
        return mob.isInLove() && mob.isFull() && farFromNest();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        repathDelay = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (--repathDelay <= 0) {
            repathDelay = 10;
            if (!mob.followRouteHome(speed)) {
                Vec3 nest = Vec3.atBottomCenterOf(mob.getNestPos());
                mob.walkTo(nest.x, nest.y, nest.z, speed, 0);
            }
        }
    }
}

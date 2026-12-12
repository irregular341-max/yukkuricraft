package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// A Yukkuri carrying food walks to its nest and puts it in the stash. If it has no nest, it drops the food.
@SuppressWarnings("resource") // Level needs no closing
public class StoreFoodGoal extends Goal {
    private static final double ARRIVE_DISTANCE_SQR = 2.25; // 1.5 blocks, squared
    private static final int TIME_LIMIT = 400;

    private final YukkuriEntity mob;
    private final double speed;
    private int repathDelay;
    private int ticks;

    public StoreFoodGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!mob.isCarryingFood()) {
            return false;
        }
        if (!mob.hasNest()) {
            mob.dropCarriedFood(); // nowhere to store it
            return false;
        }
        return !mob.isRainyWeather() && mob.isReadyToStore(); // waits out the rain, and batches up grass dango
    }

    @Override
    public boolean canContinueToUse() {
        return mob.isCarryingFood() && mob.hasNest() && !mob.isRainyWeather() && ticks < TIME_LIMIT;
    }

    @Override
    public void start() {
        repathDelay = 0;
        ticks = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        ticks++;
        BlockPos nest = mob.getNestPos();
        if (nest == null) {
            return; // lost its nest while walking: canContinueToUse ends the goal
        }
        Vec3 center = Vec3.atCenterOf(nest);

        if (mob.distanceToSqr(center) <= ARRIVE_DISTANCE_SQR) {
            mob.noteHomeRoute(true);
            mob.storeCarriedFood();
            return;
        }
        if (--repathDelay <= 0) {
            repathDelay = 10;
            boolean routed = mob.followRouteHome(speed) || mob.walkTo(center.x, center.y, center.z, speed, 0);
            mob.noteHomeRoute(routed);
        }
    }
}

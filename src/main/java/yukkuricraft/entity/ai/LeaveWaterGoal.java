package yukkuricraft.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// Water hurts Yukkuri, so one that ends up in it heads for dry land straight away.
public class LeaveWaterGoal extends Goal {
    private final YukkuriEntity mob;
    private final double speed;
    private int repathDelay;

    public LeaveWaterGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.isInWater();
    }

    @Override
    public boolean canContinueToUse() {
        return mob.isInWater();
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
            // A random spot on dry land nearby (this never picks a spot in water)
            Vec3 land = LandRandomPos.getPos(mob, 15, 7);
            if (land != null) {
                mob.getNavigation().moveTo(land.x, land.y, land.z, speed);
            }
        }
    }
}

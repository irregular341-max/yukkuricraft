package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// A hungry Yukkuri goes to its home nest and eats from the nest's stash, if there's something there it's
// allowed to eat (see YukkuriEntity.canEatStashItem: babies eat anything; adults at night, when starving,
// pregnant or just given birth, and they leave the sweets unless they're starving).
@SuppressWarnings("resource") // Level needs no closing
public class EatStashGoal extends Goal {
    private static final double EAT_DISTANCE_SQR = 2.25;    // 1.5 blocks, squared
    private static final double MAX_TRIP_SQR = 32.0 * 32.0; // won't set off from further away than this
    private static final int TIME_LIMIT = 600;

    private final YukkuriEntity mob;
    private final double speed;
    private int cooldown;
    private int repathDelay;
    private int ticks;

    public EatStashGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 20;

        BlockPos home = mob.getHomePos();
        return home != null && mob.isHungry()
                && mob.distanceToSqr(Vec3.atCenterOf(home)) <= MAX_TRIP_SQR
                && mob.hasEatableStash(home);
    }

    @Override
    public boolean canContinueToUse() {
        BlockPos home = mob.getHomePos();
        return home != null && mob.isHungry() && ticks < TIME_LIMIT && mob.hasEatableStash(home);
    }

    @Override
    public void start() {
        ticks = 0;
        repathDelay = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        ticks++;
        BlockPos home = mob.getHomePos();
        if (home == null) {
            return; // lost its home: canContinueToUse ends the goal
        }
        Vec3 center = Vec3.atCenterOf(home);
        mob.getLookControl().setLookAt(center.x, center.y, center.z);

        if (mob.distanceToSqr(center) <= EAT_DISTANCE_SQR) {
            mob.noteHomeRoute(true);
            ItemStack eaten = mob.eatFromStash(home);
            if (!eaten.isEmpty() && mob.level() instanceof ServerLevel level) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, eaten),
                        mob.getX(), mob.getY() + 0.2, mob.getZ(), 8, 0.15, 0.1, 0.15, 0.05);
            }
            return;
        }
        if (--repathDelay <= 0) {
            repathDelay = 10;
            boolean routed = mob.followRouteHome(speed) || mob.walkTo(center.x, center.y, center.z, speed, 0);
            mob.noteHomeRoute(routed);
        }
    }
}

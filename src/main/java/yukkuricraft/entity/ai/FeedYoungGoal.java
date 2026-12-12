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

// Babies can't eat from the nest stash themselves (unless both parents are dead): a parent has to feed them.
//  - With two parents at a nest, one (the keeper) stays home and feeds the little ones while the other forages.
//  - With one parent, it goes about its business and comes back to feed them whenever they get hungry.
// A feeding parent walks up to the hungriest baby near the nest, takes an item out of the stash (sweets first, they're
// for the little ones) and feeds it, until every baby is full or the stash runs dry.
// See YukkuriEntity.getFeedRole for who does what.
@SuppressWarnings("resource") // Level needs no closing
public class FeedYoungGoal extends Goal {
    private static final double FEED_DISTANCE_SQR = 6.25;     // 2.5 blocks to the baby
    private static final double HOME_AREA_SQR = 100.0;        // feeds only within 10 blocks of the nest
    private static final double MAX_TRIP_SQR = 32.0 * 32.0;   // won't set off from further away than this
    private static final int FEED_INTERVAL = 20;              // ticks between bites
    private static final int TIME_LIMIT = 1200;

    private final YukkuriEntity mob;
    private final double speed;
    private YukkuriEntity baby;
    private int cooldown;
    private int repathDelay;
    private int feedDelay;
    private int ticks;

    public FeedYoungGoal(YukkuriEntity mob, double speed) {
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

        BlockPos nest = mob.getNestPos();
        if (nest == null || mob.getFeedRole() == YukkuriEntity.FeedRole.NONE
                || mob.distanceToSqr(Vec3.atCenterOf(nest)) > MAX_TRIP_SQR) {
            return false;
        }
        return mob.hasFoodForYoung() && mob.pickHungryYoung() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return mob.getNestPos() != null && ticks < TIME_LIMIT && mob.hasFoodForYoung()
                && mob.pickHungryYoung() != null;
    }

    @Override
    public void start() {
        ticks = 0;
        repathDelay = 0;
        feedDelay = 0;
        baby = null;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        baby = null;
        cooldown = 100; // give the foraging a chance before checking again
    }

    @Override
    public void tick() {
        ticks++;
        BlockPos nest = mob.getNestPos();
        if (nest == null) {
            return; // lost its nest: canContinueToUse ends the goal
        }
        Vec3 nestCenter = Vec3.atCenterOf(nest);

        // Not at home yet: get back to the nest first
        if (mob.distanceToSqr(nestCenter) > HOME_AREA_SQR) {
            if (--repathDelay <= 0) {
                repathDelay = 10;
                boolean routed = mob.followRouteHome(speed)
                        || mob.walkTo(nestCenter.x, nestCenter.y, nestCenter.z, speed, 0);
                mob.noteHomeRoute(routed);
            }
            return;
        }

        if (baby == null || !baby.isAlive() || !baby.isBaby() || !mob.isHungryYoung(baby)) {
            baby = mob.pickHungryYoung();
            if (baby == null) {
                return;
            }
        }
        mob.getLookControl().setLookAt(baby);

        if (mob.distanceToSqr(baby) > FEED_DISTANCE_SQR) {
            if (--repathDelay <= 0) {
                repathDelay = 10;
                mob.walkTo(baby.getX(), baby.getY(), baby.getZ(), speed, 0);
            }
            return;
        }

        mob.getNavigation().stop();
        if (--feedDelay <= 0) {
            feedDelay = FEED_INTERVAL;
            ItemStack fed = mob.feedYoung(baby);
            if (!fed.isEmpty() && mob.level() instanceof ServerLevel level) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, fed),
                        baby.getX(), baby.getY() + 0.2, baby.getZ(), 8, 0.1, 0.1, 0.1, 0.05);
            }
        }
    }
}

package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// Sends a Yukkuri back to its home (an adult's nest, a baby's birth nest):
//  - at night, or for a pregnant Yukkuri: wherever it is, it walks right onto the nest block and stays there
//    (unless it's hungry and there's stash to eat nearby: then it eats first), and
//  - for a newborn (Pakokuri), when it has strayed past its leash radius (plus a small margin), until it's back.
// Adolescents and adults have no leash: they can roam anywhere, and the trail they leave leads them home.
// The way back is the trail of breadcrumbs it left on the way out (see YukkuriEntity.followRouteHome), so it
// retraces a route it knows is walkable. With no trail left it paths straight to the nest.
// If it can't find any way home for a full minute (it's trapped or walled in), it abandons that home.
// Once home at night it stays there: the other goals check shouldStayHome().
public class GoHomeGoal extends Goal {
    // Set to true to print what the goal is doing to the console while you test, false when it works
    private static final boolean DEBUG = false;

    private static final double ARRIVE_DISTANCE_SQR = 0.25;    // half a block: standing on the nest block
    private static final double FINAL_APPROACH_SQR = 4.0;      // within 2 blocks it steps straight onto the block
    private static final double BABY_STRAY_MARGIN = 0.5;       // newborns are called back almost as soon as they leave

    private final YukkuriEntity mob;
    private final double speed;
    private int repathDelay;

    public GoHomeGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    private Vec3 homeSpot() {
        return Vec3.atBottomCenterOf(mob.getHomePos());
    }

    private double distanceToHomeSqr() {
        return mob.distanceToSqr(homeSpot());
    }

    private double strayLimit() {
        return mob.getLeashRadius() + BABY_STRAY_MARGIN;
    }

    @Override
    public boolean canUse() {
        if (mob.getHomePos() == null) {
            return false;
        }
        double distance = distanceToHomeSqr();
        boolean tooFar = mob.isLeashed() && distance > strayLimit() * strayLimit();
        boolean nightAndAway = mob.mustBeHome() && distance > ARRIVE_DISTANCE_SQR && !mob.isFeedingAtHome();
        return tooFar || nightAndAway;
    }

    @Override
    public boolean canContinueToUse() {
        if (mob.getHomePos() == null) {
            return false;
        }
        double distance = distanceToHomeSqr();
        if (mob.mustBeHome()) {
            return distance > ARRIVE_DISTANCE_SQR && !mob.isFeedingAtHome();
        }
        // A newborn that strayed: keep going until back inside the leash
        return mob.isLeashed() && distance > (double) mob.getLeashRadius() * mob.getLeashRadius();
    }

    @Override
    public void start() {
        repathDelay = 0;
        if (DEBUG) {
            BlockPos home = mob.getHomePos();
            System.out.println("[GoHomeGoal] start: baby=" + mob.isBaby() + " night=" + mob.isNightTime()
                    + " home=" + home + " distance=" + Math.sqrt(distanceToHomeSqr()));
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        if (DEBUG) {
            System.out.println("[GoHomeGoal] stop: distance=" + Math.sqrt(distanceToHomeSqr()));
        }
    }

    @Override
    public void tick() {
        Vec3 spot = homeSpot();

        // The last step: close to the nest with nothing in the way, so walk straight onto the block
        // instead of stopping in front of it
        if (distanceToHomeSqr() <= FINAL_APPROACH_SQR && isClearLine(spot)) {
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, speed);
            mob.noteHomeRoute(true);
            return;
        }

        if (--repathDelay <= 0) {
            repathDelay = 10;
            // Retrace the trail it left on the way out; with no trail left, find a route to the nest
            boolean routed = mob.followRouteHome(speed)
                    || mob.walkTo(spot.x, spot.y, spot.z, speed, 0);
            if (DEBUG && !routed) {
                System.out.println("[GoHomeGoal] no walkable route to " + mob.getHomePos()
                        + " from " + mob.blockPosition());
            }
            // A long run of "no way home" makes it give the home up (see YukkuriEntity.abandonHome)
            mob.noteHomeRoute(routed);
        }
    }

    // Is there nothing solid between the Yukkuri and the nest block?
    private boolean isClearLine(Vec3 target) {
        Vec3 from = mob.position().add(0.0, 0.2, 0.0);
        Vec3 to = target.add(0.0, 0.2, 0.0);
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }
}

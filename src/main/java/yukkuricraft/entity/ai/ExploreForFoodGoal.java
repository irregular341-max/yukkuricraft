package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// An adult that needs food but remembers nowhere good to get it goes looking in new places. It walks to the
// nearest area it hasn't been to (see ExploredMap), looks around for a moment, and moves on to the next one.
// Areas it has already searched are skipped, so it spreads out from home instead of checking the same ground
// again. The waypoints it lays down on the way are how it finds its way back.
//
// Low priority, so finding food always interrupts it: the usual food goals take over, and whatever it finds
// is remembered as a food site for next time.
@SuppressWarnings("resource") // Level needs no closing
public class ExploreForFoodGoal extends Goal {
    // Set to true to print what the goal is doing to the console while you test, false when it works
    private static final boolean DEBUG = false;

    private static final double ARRIVE_DISTANCE_SQR = 36.0; // 6 blocks: close enough to look around
    private static final double NEAR_PATHING_RANGE = 40.0;  // beyond this, head in its direction instead of planning the route
    private static final int LINGER_TICKS = 60;             // how long to look around after arriving
    private static final int TIME_LIMIT = 3000;
    private static final int STUCK_CHECK_TICKS = 100;
    private static final double STUCK_PROGRESS = 3.0;
    private static final int MAX_NO_ROUTE = 3;

    private enum Phase { TRAVEL, LOOK }

    private final YukkuriEntity mob;
    private final double speed;
    private BlockPos target;
    private Phase phase;
    private int cooldown;
    private int repathDelay;
    private int totalTicks;
    private int stuckTimer;
    private int noRouteCount;
    private int lingerTicks;
    private int arrivedTick;
    private double bestDistance;
    private boolean done;

    public ExploreForFoodGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 40 + mob.getRandom().nextInt(40);

        if (!mob.wantsToExplore() || !mob.canGrief()) {
            return false;
        }
        BlockPos cell = mob.pickExploreTarget();
        if (cell == null) {
            return false; // everything within range has been looked at recently
        }
        // The cell's centre, on the ground there
        this.target = mob.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cell);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && target != null && totalTicks < TIME_LIMIT && mob.canGrief() && mob.needsFood();
    }

    @Override
    public void start() {
        phase = Phase.TRAVEL;
        totalTicks = 0;
        stuckTimer = 0;
        noRouteCount = 0;
        lingerTicks = 0;
        repathDelay = 0;
        done = false;
        bestDistance = Math.sqrt(mob.distanceToSqr(Vec3.atBottomCenterOf(target)));
        if (DEBUG) {
            System.out.println("[ExploreForFoodGoal] start: target=" + target + " distance=" + bestDistance);
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        cooldown = 20; // pick the next area soon
    }

    @Override
    public void tick() {
        totalTicks++;
        Vec3 spot = Vec3.atBottomCenterOf(target);

        if (phase == Phase.LOOK) {
            mob.getNavigation().stop();
            if (++lingerTicks >= LINGER_TICKS) {
                if (mob.getLastFoodEventTick() < arrivedTick) {
                    mob.markAreaBarren(target); // looked around and found nothing: a strike against this area
                }
                done = true; // searched: the next area is picked from here
            }
            return;
        }

        double distanceSqr = mob.distanceToSqr(spot);
        if (distanceSqr <= ARRIVE_DISTANCE_SQR) {
            mob.markAreaExplored(target);
            arrivedTick = mob.tickCount;
            phase = Phase.LOOK;
            lingerTicks = 0;
            mob.getNavigation().stop();
            return;
        }

        double distance = Math.sqrt(distanceSqr);
        if (distance < bestDistance - STUCK_PROGRESS) {
            bestDistance = distance;
            stuckTimer = 0;
        } else if (++stuckTimer >= STUCK_CHECK_TICKS) {
            giveUp();
            return;
        }

        if (--repathDelay <= 0) {
            repathDelay = 20;
            if (distance > NEAR_PATHING_RANGE) {
                mob.getNavigation().moveTo(spot.x, spot.y, spot.z, speed);
            } else if (!mob.walkTo(spot.x, spot.y, spot.z, speed, 3)) {
                if (++noRouteCount >= MAX_NO_ROUTE) {
                    giveUp(); // no walkable route there: water, a cliff or a wall is in the way
                }
            }
        }
    }

    // Can't get there: the waypoint it's at is a dead end for exploring, and the area is written off for a
    // while. (Counting it as explored would make the areas behind it look reachable, and it would try each.)
    private void giveUp() {
        mob.markDeadEnd(target);
        if (DEBUG) {
            System.out.println("[ExploreForFoodGoal] gave up on " + target);
        }
        done = true;
    }
}

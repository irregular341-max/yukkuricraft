package yukkuricraft.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.FoodSite;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// An adult that wants food (hungry, or full and stocking up the nest) and has no food nearby sets off for the
// best place it remembers finding food before, however far away. Its mate's memories count too: they swap them
// when they're together at the nest. This is how a pair finds its way back to a player's farm again and again.
//
// It follows the waypoints it knows (see YukkuriEntity.followRouteTo) and walks the rest directly.
// The trip only handles getting there. Once the Yukkuri arrives, the usual goals take over (eat blocks, pick up
// food, harvest crops, carry it home along the trail it left on the way out). If it arrives and finds nothing,
// the site is marked as a failure, and sites that keep failing are forgotten.
//
// This goal has a low priority so that finding food on the way, or at the site, always interrupts it.
public class RevisitFoodGoal extends Goal {
    // Set to true to print what the goal is doing to the console while you test, false when it works
    private static final boolean DEBUG = false;

    private static final double ARRIVE_DISTANCE_SQR = 36.0; // 6 blocks: close enough for the food goals to see it
    private static final double NEAR_PATHING_RANGE = 40.0;  // beyond this, head in its direction instead of planning the route
    private static final int LINGER_TICKS = 100;            // how long to look around after arriving
    private static final int TIME_LIMIT = 6000;             // give up on a trip after 5 minutes
    private static final int STUCK_CHECK_TICKS = 100;       // no progress for this long means it's stuck
    private static final double STUCK_PROGRESS = 3.0;       // blocks closer that count as progress
    private static final int MAX_NO_ROUTE = 3;              // route checks that fail before giving up

    private enum Phase { TRAVEL, SEARCH }

    private final YukkuriEntity mob;
    private final double speed;
    private FoodSite site;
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
    private boolean reported;

    public RevisitFoodGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    private boolean canGrief() {
        return mob.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    // Count stuck and linger time every tick, not every other tick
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
        cooldown = 100 + mob.getRandom().nextInt(100);

        if (!mob.wantsFoodTrip() || !canGrief()) {
            return false;
        }
        this.site = mob.pickFoodSite();
        return this.site != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && site != null && totalTicks < TIME_LIMIT
                && !mob.shouldStayHome() && canGrief()
                && (phase == Phase.SEARCH || mob.wantsFoodTrip());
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
        reported = false;
        bestDistance = Math.sqrt(mob.distanceToSqr(Vec3.atCenterOf(site.pos)));
        if (DEBUG) {
            System.out.println("[RevisitFoodGoal] start: site=" + site.pos + " wins=" + site.wins
                    + " fails=" + site.fails + " distance=" + bestDistance);
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        // Interrupted while looking around (usually because it found food and a food goal took over)
        if (phase == Phase.SEARCH && !reported && site != null) {
            report(mob.getLastFoodEventTick() >= arrivedTick);
        }
    }

    @Override
    public void tick() {
        totalTicks++;
        Vec3 target = Vec3.atCenterOf(site.pos);

        if (phase == Phase.SEARCH) {
            mob.getNavigation().stop();
            if (mob.getLastFoodEventTick() >= arrivedTick) {
                report(true);
                done = true;
            } else if (++lingerTicks >= LINGER_TICKS) {
                report(false);
                done = true;
            }
            return;
        }

        double distanceSqr = mob.distanceToSqr(target);
        if (distanceSqr <= ARRIVE_DISTANCE_SQR) {
            phase = Phase.SEARCH;
            arrivedTick = mob.tickCount;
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
            travel(target, distance);
        }
    }

    private void travel(Vec3 target, double distance) {
        // It has been to this site before, so it usually knows a route there along its waypoints
        if (mob.followRouteTo(site.pos, speed)) {
            return;
        }
        if (distance > NEAR_PATHING_RANGE) {
            // Too far to plan the whole route: head its way, and the path planner gets as far as it can each time
            mob.getNavigation().moveTo(target.x, target.y, target.z, speed);
        } else if (!mob.walkTo(target.x, target.y, target.z, speed, 3)) {
            if (++noRouteCount >= MAX_NO_ROUTE) {
                giveUp(); // no walkable route: a fence or a cliff is in the way
            }
        }
    }

    private void giveUp() {
        report(false);
        done = true;
    }

    private void report(boolean foundFood) {
        if (reported || site == null) {
            return;
        }
        reported = true;
        mob.noteTripResult(site, foundFood);
        if (DEBUG) {
            System.out.println("[RevisitFoodGoal] result: site=" + site.pos + " found=" + foundFood
                    + " wins=" + site.wins + " fails=" + site.fails);
        }
    }
}

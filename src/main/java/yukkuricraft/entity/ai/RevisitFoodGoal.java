package yukkuricraft.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.Abundance;
import yukkuricraft.entity.FoodSite;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// An adult that wants food (hungry, or full and stocking up the nest) and has no food nearby sets off for the
// best place it remembers finding food before, however far away. Its mate's memories count too: they swap them
// when they're together at the nest. This is how a pair finds its way back to a player's farm again and again.
//
// It follows the waypoints it knows (see YukkuriEntity.followRouteTo) and walks the rest directly.
// The trip only handles getting there. Once the Yukkuri arrives, the usual goals take over (eat blocks, pick up
// food, harvest crops, carry it home along the trail it left on the way out). If it arrives, looks around and finds nothing in sight,
// the site is marked as a failure, and sites that keep failing are forgotten.
//
// This goal has a low priority so that finding food on the way, or at the site, always interrupts it.
public class RevisitFoodGoal extends Goal {
    // Set to true to print what the goal is doing to the console while you test, false when it works
    private static final boolean DEBUG = false;

    private static final double ARRIVE_DISTANCE_SQR = 6.25; // 2.5 blocks: it counts as having been to a hunting ground only once it is really there
    private static final double NEAR_PATHING_RANGE = 16.0;  // beyond this, head in its direction instead of planning the route (matches how far it can path)
    private static final int LINGER_TICKS = 100;            // how long to look around after arriving
    private static final int TIME_LIMIT = 6000;             // give up on a trip after 5 minutes
    private static final int STUCK_CHECK_TICKS = 100;       // every 5 seconds it checks it has actually got somewhere
    private static final double STUCK_MOVE_SQR = 9.0;       // moving less than 3 blocks in that time means it's stuck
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
    private Vec3 stuckAnchor;   // where it was at the last stuck check
    private boolean done;
    private boolean reported;
    private boolean invited; // going along on a partner's trip rather than setting off by itself

    public RevisitFoodGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    // Count stuck and linger time every tick, not every other tick
    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        // Its partner found a ground with lots and lots of food and asked it along: no waiting around
        FoodSite invitation = mob.takeTripInvitation();
        if (invitation != null && mob.canGrief()) {
            this.site = invitation;
            this.invited = true;
            return true;
        }
        this.invited = false;
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 100 + mob.getRandom().nextInt(100);

        if (!mob.wantsFoodTrip() || !mob.canGrief()) {
            return false;
        }
        this.site = mob.pickFoodSite();
        return this.site != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && site != null && totalTicks < TIME_LIMIT
                && !mob.shouldStayHome() && mob.canGrief()
                && (phase == Phase.SEARCH || (invited ? mob.canKeepJoiningTrip() : mob.wantsFoodTrip()));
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
        stuckAnchor = mob.position();
        if (!invited && site.isSurveyed() && site.abundance() == Abundance.LOTS_AND_LOTS) {
            mob.inviteMateTo(site); // lots and lots: bring the partner too, to carry more home
        }
        if (DEBUG) {
            System.out.println("[RevisitFoodGoal] start: site=" + site.pos + " wins=" + site.wins
                    + " fails=" + site.fails + " distance=" + Math.sqrt(mob.distanceToSqr(Vec3.atCenterOf(site.pos))));
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        // Interrupted while looking around (a food goal took over, or rain, night or a hungry baby called it home).
        // Only a find counts: being interrupted before it finished looking says nothing about the site being empty.
        if (phase == Phase.SEARCH && !reported && site != null && mob.getLastFoodEventTick() >= arrivedTick) {
            report(true);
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
                // Nothing eaten or picked up while it looked around, but is there food in sight that the food goals
                // simply haven't got to (their search is on a timer)? Only a place with none counts as empty.
                report(mob.surveyFood(site) != Abundance.NONE);
                done = true;
            }
            return;
        }

        double distanceSqr = mob.distanceToSqr(target);
        if (distanceSqr <= ARRIVE_DISTANCE_SQR) {
            phase = Phase.SEARCH;
            arrivedTick = mob.tickCount;
            lingerTicks = 0;
            mob.surveyFood(site); // count what's here before it starts eating it
            mob.anchorSite(site); // and make sure it is a waypoint, joined to the way it came
            mob.getNavigation().stop();
            return;
        }

        double distance = Math.sqrt(distanceSqr);
        // Stuck means not getting anywhere, not "not getting closer": the way round a wall leads away from the
        // destination for a while
        if (++stuckTimer >= STUCK_CHECK_TICKS) {
            stuckTimer = 0;
            if (mob.position().distanceToSqr(stuckAnchor) < STUCK_MOVE_SQR) {
                giveUp();
                return;
            }
            stuckAnchor = mob.position();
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
        } else if (!mob.walkTo(target.x, target.y, target.z, speed, 1)) {
            // The waypoints brought it as near as they could but it can't walk the rest (a wall in the way): the
            // waypoint it finished at is on the wrong side, so try another way in before giving up
            if (!mob.rejectRouteEnd() && ++noRouteCount >= MAX_NO_ROUTE) {
                giveUp(); // no walkable route: a fence or a cliff is in the way
            }
        }
    }

    // Couldn't get there (a fence, a cliff, a long detour). That says nothing about whether there is food, so the site
    // isn't marked as empty: it is only left alone for a short while.
    private void giveUp() {
        if (!reported && site != null) {
            reported = true;
            mob.noteTripBlocked(site);
        }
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

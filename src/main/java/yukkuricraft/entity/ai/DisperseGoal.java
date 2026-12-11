package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.FoodSite;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// A young adult that was born at a nest but has none of its own has to leave and find new territory. It may not
// settle within the dispersal distance of the nest it was born at (see YukkuriEntity.isFarEnoughFromNatal),
// so this goal walks it away:
//  - toward a food site it learned from its parents, if one is far enough from where it was born, or
//  - otherwise in a roughly steady direction, in hops of a few dozen blocks.
// Between hops it waits a while so the settle and nest-building goals can look around. If nothing turns up
// it hops again, further on.
public class DisperseGoal extends Goal {
    // Set to true to print what the goal is doing to the console while you test, false when it works
    private static final boolean DEBUG = false;

    private static final int HOP_MIN = 24;                  // blocks per hop
    private static final int HOP_MAX = 40;
    private static final double ARRIVE_DISTANCE_SQR = 25.0; // 5 blocks: the hop is done
    private static final double NEAR_PATHING_RANGE = 40.0;  // beyond this, head in its direction instead of planning the route
    private static final int EXPLORE_WAIT = 1200;           // ticks to look around after a hop before hopping again
    private static final int STUCK_CHECK_TICKS = 100;
    private static final double STUCK_PROGRESS = 3.0;
    private static final int TIME_LIMIT = 3000;

    private final YukkuriEntity mob;
    private final double speed;
    private BlockPos target;
    private BlockPos lastSiteTarget;
    private double heading;          // direction of travel in radians, kept between hops
    private boolean hasHeading;
    private long nextHopTick;
    private int totalTicks;
    private int stuckTimer;
    private int repathDelay;
    private double bestDistance;
    private boolean done;

    public DisperseGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    private boolean canGrief() {
        return mob.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (!mob.isDispersing()) {
            return false;
        }
        BlockPos natal = mob.getNatalNestPos();
        double dispersal = mob.getDispersalDistance();
        boolean tooClose = natal.distSqr(mob.blockPosition()) < dispersal * dispersal;
        // Close to home it leaves at once; far enough away it only moves on once it has had time to look around
        if (!tooClose && mob.tickCount < nextHopTick) {
            return false;
        }
        this.target = chooseTarget();
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && target != null && mob.isDispersing() && totalTicks < TIME_LIMIT
                && !mob.isRainyWeather();
    }

    @Override
    public void start() {
        totalTicks = 0;
        stuckTimer = 0;
        repathDelay = 0;
        done = false;
        bestDistance = Math.sqrt(mob.distanceToSqr(Vec3.atBottomCenterOf(target)));
        if (DEBUG) {
            System.out.println("[DisperseGoal] start: target=" + target + " distance=" + bestDistance
                    + " natal=" + mob.getNatalNestPos());
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        // Wait before the next hop so nest building and settling get a turn
        nextHopTick = mob.tickCount + EXPLORE_WAIT;
    }

    @Override
    public void tick() {
        totalTicks++;
        Vec3 spot = Vec3.atBottomCenterOf(target);
        double distanceSqr = mob.distanceToSqr(spot);

        if (distanceSqr <= ARRIVE_DISTANCE_SQR) {
            done = true;
            return;
        }

        double distance = Math.sqrt(distanceSqr);
        if (distance < bestDistance - STUCK_PROGRESS) {
            bestDistance = distance;
            stuckTimer = 0;
        } else if (++stuckTimer >= STUCK_CHECK_TICKS) {
            // Blocked: turn well away from this heading next time
            heading += Math.PI / 2.0 + mob.getRandom().nextDouble() * Math.PI / 2.0;
            done = true;
            return;
        }

        if (--repathDelay <= 0) {
            repathDelay = 20;
            if (distance > NEAR_PATHING_RANGE) {
                mob.getNavigation().moveTo(spot.x, spot.y, spot.z, speed);
            } else if (!mob.walkTo(spot.x, spot.y, spot.z, speed, 3)) {
                heading += Math.PI / 2.0; // no walkable route that way
                done = true;
            }
        }
    }

    // Where to go next: a food site its parents knew about (and that's far from the birth nest), else a
    // hop in a steady direction away from where it was born.
    private BlockPos chooseTarget() {
        BlockPos natal = mob.getNatalNestPos();
        double dispersal = mob.getDispersalDistance();

        FoodSite bestSite = null;
        for (FoodSite site : mob.getFoodSites()) {
            boolean farFromBirth = site.pos.distSqr(natal) >= dispersal * dispersal;
            boolean notHere = site.pos.distSqr(mob.blockPosition()) > 100.0;
            if (farFromBirth && notHere && !site.pos.equals(lastSiteTarget)
                    && (bestSite == null || site.quality() > bestSite.quality())) {
                bestSite = site;
            }
        }
        if (bestSite != null) {
            lastSiteTarget = bestSite.pos;
            return bestSite.pos;
        }

        if (!hasHeading) {
            // Start by heading directly away from the birth nest (or any way at all if standing on it)
            double dx = mob.getX() - (natal.getX() + 0.5);
            double dz = mob.getZ() - (natal.getZ() + 0.5);
            heading = (dx * dx + dz * dz < 1.0)
                    ? mob.getRandom().nextDouble() * Math.PI * 2.0
                    : Math.atan2(dz, dx);
            hasHeading = true;
        }
        double angle = heading + (mob.getRandom().nextDouble() - 0.5) * 1.4; // up to about 40 degrees either way
        heading = angle;

        Level level = mob.level();
        for (int length = HOP_MIN + mob.getRandom().nextInt(HOP_MAX - HOP_MIN + 1); length >= 8; length -= 8) {
            BlockPos column = BlockPos.containing(mob.getX() + Math.cos(angle) * length,
                    mob.getY(), mob.getZ() + Math.sin(angle) * length);
            if (level.isLoaded(column)) {
                return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            }
        }
        return null;
    }
}

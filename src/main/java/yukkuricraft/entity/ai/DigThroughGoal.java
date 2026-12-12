package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.DigPlanner;
import yukkuricraft.entity.FoodSite;
import yukkuricraft.entity.WaypointMap;
import yukkuricraft.entity.YukkuriEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Tunnels past something in the way, a few blocks at a time (see DigPlanner for the rules). Each block takes time
// and hunger (see DigWork), so it only does it when it is worth it. The reasons, in the order it considers them:
//  - HOME: it has been unable to find a way home for a while, so it digs one before it would give the nest up;
//  - FOOD: it can see food it can't walk to (carrots behind a wall, an item beyond a fence);
//  - SITE: a Mr. Hunting Ground it still thinks has food turned out to be walled off;
//  - EXPLORE: somewhere it wanted to explore turned out to be walled off;
//  - SHORTCUT: two places on its map that are close together but a long walk apart, and a tunnel would save
//    much more walking than it costs to dig (see WaypointMap.findShortcuts). Only done when it is comfortably fed.
// Every tunnel it digs becomes a link on its waypoint map, so from then on its routes use it. It does nothing if
// mobGriefing is off. There are two copies of the goal: the HOME one has a high priority so it can interrupt the
// failing walk home; the other handles the rest.
@SuppressWarnings("resource") // Level needs no closing
public class DigThroughGoal extends Goal {
    private static final int FOOD_RANGE = 8;
    private static final int FOOD_HEIGHT = 3;
    private static final int FOOD_TRY_LIMIT = 4;           // unreachable foods to try planning a tunnel to
    private static final int SEARCH_INTERVAL = 100;        // looks for things worth digging to this often
    private static final int HOME_SEARCH_INTERVAL = 20;
    private static final int MIN_HUNGER = 3;               // too hungry to dig
    private static final int SHORTCUT_HUNGER = 12;         // a shortcut is a luxury: only when comfortably fed
    private static final int TRIP_HUNGER = 10;             // only goes digging for visible food when hungry like this, or stocking up
    private static final int HOME_BLOCKED_TICKS = 200;     // it's been unable to get home this long
    private static final double HOME_RANGE_SQR = 576.0;    // and home is within 24 blocks
    private static final int TIME_LIMIT = 600;
    private static final int RETRY_AFTER = 2400;           // it doesn't dig for the same goal again for 2 minutes
    private static final double REACH_DISTANCE_SQR = 2.25;
    private static final double EXIT_NEAR_SQR = 4.0;       // a shortcut's tunnel must come out this close to the far waypoint

    private enum Phase { WALK_TO_START, DIG, WALK_THROUGH }

    private enum Reason {
        HOME("to get home"), FOOD("to reach food"), SITE("to reach a Mr. Hunting Ground"),
        EXPLORE("to get somewhere new"), SHORTCUT("a shortcut");

        final String label;

        Reason(String label) {
            this.label = label;
        }
    }

    private final YukkuriEntity mob;
    private final double speed;
    private final boolean forHome;
    private final DigWork work;
    private final Map<BlockPos, Integer> tried = new HashMap<>(); // goal -> tick it may be tried again

    private DigPlanner.Plan plan;
    private BlockPos start;
    private BlockPos goal;
    private Reason reason = Reason.FOOD;
    @Nullable
    private FoodSite site;
    private Phase phase;
    private int digIndex;
    private int totalTicks;
    private int repathDelay;
    private int nextSearchTick;
    private boolean done;

    public DigThroughGoal(YukkuriEntity mob, double speed, boolean forHome) {
        this.mob = mob;
        this.speed = speed;
        this.forHome = forHome;
        this.work = new DigWork(mob);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    // What it is digging for, for the gohei: "to get home", "a shortcut"...
    public String reasonLabel() {
        return reason.label;
    }

    @Override
    public boolean canUse() {
        if (!mob.canForage() || mob.tickCount < nextSearchTick || !mob.canGrief() || mob.getHunger() < MIN_HUNGER) {
            return false;
        }
        nextSearchTick = mob.tickCount + (forHome ? HOME_SEARCH_INTERVAL : SEARCH_INTERVAL) + mob.getRandom().nextInt(20);
        if (forHome) {
            return mob.isHomeBlocked(HOME_BLOCKED_TICKS) && planHome();
        }
        if (mob.shouldStayHome()) {
            return false;
        }
        boolean hungry = mob.getHunger() <= TRIP_HUNGER || mob.wantsToStockUp();
        return (hungry && planFood())
                || (mob.needsFood() && (planSite() || planExplore()))
                || (mob.getHunger() >= SHORTCUT_HUNGER && planShortcut());
    }

    // ---- Finding something worth a tunnel ----

    private boolean planHome() {
        BlockPos home = mob.getHomePos();
        if (home == null || mob.distanceToSqr(Vec3.atCenterOf(home)) > HOME_RANGE_SQR || mob.canWalkTo(home, 1)) {
            return false; // no home, too far, or it can get there after all
        }
        return planFrom(approachPoint(home), home, Reason.HOME);
    }

    // Food it can see but can't walk to: tries the nearest few until one can be tunnelled to
    private boolean planFood() {
        Level level = mob.level();
        List<BlockPos> foods = new ArrayList<>();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
                mob.getBoundingBox().inflate(FOOD_RANGE, FOOD_HEIGHT, FOOD_RANGE),
                e -> e.isAlive() && YukkuriEntity.hungerValue(e.getItem()) > 0)) {
            foods.add(item.blockPosition());
        }
        BlockPos origin = mob.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-FOOD_RANGE, -FOOD_HEIGHT, -FOOD_RANGE),
                origin.offset(FOOD_RANGE, FOOD_HEIGHT, FOOD_RANGE))) {
            if (level.isLoaded(pos) && isFoodBlock(level.getBlockState(pos))) {
                foods.add(pos.immutable());
            }
        }
        foods.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        int tested = 0;
        for (BlockPos food : foods) {
            if (tested++ >= FOOD_TRY_LIMIT) {
                break;
            }
            if (!mob.canWalkTo(food, 1) && planFrom(approachPoint(food), food, Reason.FOOD)) {
                return true;
            }
        }
        return false;
    }

    // Ripe crops and edible plants (grass isn't worth a tunnel)
    private static boolean isFoodBlock(BlockState state) {
        return state.is(BlockTags.CROPS) ? YukkuriEntity.isForageable(state) : YukkuriEntity.blockHungerValue(state) > 0;
    }

    // A hunting ground it still thinks has food, which it couldn't get to
    private boolean planSite() {
        FoodSite blocked = mob.blockedSite();
        if (blocked == null || !planFrom(approachPoint(blocked.pos), blocked.pos, Reason.SITE)) {
            return false;
        }
        this.site = blocked;
        return true;
    }

    // Somewhere it tried to explore and couldn't get to
    private boolean planExplore() {
        BlockPos blocked = mob.recentDeadEnd();
        return blocked != null && planFrom(approachPoint(blocked), blocked, Reason.EXPLORE);
    }

    // Two waypoints on its map that are near each other but far apart by the way it knows: dig between them if the
    // walking saved is worth more than the digging (see YukkuriEntity.SHORTCUT_SAVING_PER_BLOCK)
    private boolean planShortcut() {
        for (WaypointMap.Shortcut shortcut : mob.findShortcuts()) {
            BlockPos[] ends = {shortcut.a().pos, shortcut.b().pos};
            for (int i = 0; i < 2; i++) {
                BlockPos from = ends[i];
                BlockPos to = ends[1 - i];
                if (!mob.canWalkTo(from, 2)) {
                    continue; // it can't get to this end from here
                }
                DigPlanner.Plan found = findPlan(from, to);
                if (found != null && found.exit().distSqr(to) <= EXIT_NEAR_SQR
                        && shortcut.saving() >= found.cells().size() * YukkuriEntity.SHORTCUT_SAVING_PER_BLOCK) {
                    accept(found, from, to, Reason.SHORTCUT);
                    return true;
                }
            }
        }
        return false;
    }

    // Where the walk toward the goal gets to before it is stopped (a path that can't reach still leads to the nearest spot)
    private BlockPos approachPoint(BlockPos target) {
        Path path = mob.getNavigation().createPath(target, 0);
        Node end = path == null ? null : path.getEndNode();
        return end == null ? mob.blockPosition() : end.asBlockPos();
    }

    private boolean planFrom(BlockPos from, BlockPos to, Reason why) {
        DigPlanner.Plan found = findPlan(from, to);
        if (found == null) {
            return false;
        }
        accept(found, from, to, why);
        return true;
    }

    // A tunnel toward `to` from `from`, unless it dug for that lately or none would help
    @Nullable
    private DigPlanner.Plan findPlan(BlockPos from, BlockPos to) {
        if (tried.getOrDefault(to, 0) > mob.tickCount) {
            return null;
        }
        DigPlanner.Plan found = DigPlanner.plan(mob.level(), from, to);
        if (found == null) {
            tried.put(to.immutable(), mob.tickCount + RETRY_AFTER);
        }
        return found;
    }

    private void accept(DigPlanner.Plan found, BlockPos from, BlockPos to, Reason why) {
        this.plan = found;
        this.start = from;
        this.goal = to;
        this.reason = why;
        this.site = null;
    }

    // ---- Digging ----

    @Override
    public boolean canContinueToUse() {
        return !done && plan != null && totalTicks < TIME_LIMIT && mob.canGrief() && mob.getHunger() >= MIN_HUNGER
                && (forHome || !mob.shouldStayHome());
    }

    @Override
    public void start() {
        phase = Phase.WALK_TO_START;
        digIndex = 0;
        totalTicks = 0;
        repathDelay = 0;
        done = false;
        if (tried.size() > 16) {
            tried.clear();
        }
        tried.put(goal.immutable(), mob.tickCount + RETRY_AFTER); // whatever happens, it doesn't keep digging for the same thing
    }

    @Override
    public void stop() {
        if (plan != null && phase == Phase.DIG && digIndex < plan.cells().size()) {
            work.cancel(plan.cells().get(digIndex));
        }
        mob.getNavigation().stop();
        plan = null;
    }

    @Override
    public void tick() {
        totalTicks++;
        switch (phase) {
            case WALK_TO_START -> {
                if (isNear(start)) {
                    phase = Phase.DIG;
                } else {
                    walkTo(start);
                }
            }
            case DIG -> {
                if (work.dig(plan.cells().get(digIndex)) && ++digIndex >= plan.cells().size()) {
                    phase = Phase.WALK_THROUGH;
                }
            }
            case WALK_THROUGH -> {
                if (isNear(plan.exit())) {
                    finish();
                } else {
                    walkTo(plan.exit());
                }
            }
        }
    }

    // It's through: the tunnel becomes part of its map, and what it was blocked from is open again
    private void finish() {
        done = true;
        mob.noteTunnel(start, plan.exit());
        switch (reason) {
            case HOME -> mob.noteHomeRoute(true); // the way is open: the clock on giving the home up starts again
            case SITE -> {
                if (site != null) {
                    site.unreachableUntil = 0; // try the trip again
                    site.fails = 0;
                    mob.forgiveArea(site.pos);
                }
            }
            case EXPLORE -> mob.forgiveArea(goal);
            case FOOD, SHORTCUT -> {
            }
        }
    }

    private boolean isNear(BlockPos pos) {
        return mob.distanceToSqr(Vec3.atBottomCenterOf(pos)) <= REACH_DISTANCE_SQR;
    }

    // Walks there by the pathfinder if it can, otherwise straight (the tunnel is a one-block-high gap it may not path into)
    private void walkTo(BlockPos pos) {
        if (--repathDelay <= 0) {
            repathDelay = 10;
            if (!mob.walkTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, speed, 0)) {
                mob.getMoveControl().setWantedPosition(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, speed);
            }
        }
    }
}

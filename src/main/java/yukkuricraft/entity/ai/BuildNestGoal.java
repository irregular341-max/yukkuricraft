package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.block.ModBlocks;
import yukkuricraft.entity.EasyPlace;
import yukkuricraft.entity.NestQuality;
import yukkuricraft.entity.YukkuriEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// An adult Yukkuri with no nest first tries to settle (join a different-type Yukkuri's nest, or adopt a
// free nest block or carpet). Only if that fails does it build one, at the best site it can find:
//  - an easy place that's already covered (a plank tunnel, a small room, a cave nook): the nest block goes at the
//    back of it, or
//  - dirt: it digs a burrow (2x1, 1x3, 2x2 or 3x3, always with one entrance) into a hillside, or down into flat
//    ground by a ramp, and puts the nest at the back. It leaves out any cell whose digging would open a second
//    entrance (see NestQuality.burrowsAt), so the room can end up as an irregular shape.
// Sites are ranked by their easy place's quality (see EasyPlace: walls, ceiling and floor; planks best, then built
// blocks, then natural ones; slightly larger rooms a little better), so a plank tunnel beats a stone one, which beats
// a dirt burrow. Distance only breaks ties.
// A new nest is never closer than the minimum spacing to another Yukkuri's nest.
// Without a nest, a Yukkuri weighs its options by score: if a dirt burrow it could dig would rate higher than
// the best free nest it could adopt (a carpet under leaves, say), it digs; otherwise it adopts (see
// YukkuriEntity.trySettle). It does nothing if mobGriefing is off.
@SuppressWarnings("resource") // Level needs no closing
public class BuildNestGoal extends Goal {
    private static final int SEARCH_RANGE = YukkuriEntity.BURROW_SEARCH_RANGE;
    private static final int SEARCH_HEIGHT = YukkuriEntity.BURROW_SEARCH_HEIGHT;
    private static final int SITES_TO_TEST = 16;            // best sites to test for spacing and reachability
    private static final double REACH_DISTANCE_SQR = 2.25;  // 1.5 blocks, squared
    private static final int DIG_INTERVAL = 20;             // ticks per block dug
    private static final int TIME_LIMIT = 900;              // give up after 45 seconds (a 3x3 burrow is 9 blocks)
    private static final int MIN_HUNGER = 10;               // too hungry to build before this
    private static final int FAILED_COOLDOWN = 600;         // wait this long after a failed attempt

    private enum Phase { WALK_TO_SITE, DIG, WALK_IN, PLACE }

    // stand: where the Yukkuri goes first. dig: blocks to dig out, in order. nest: where the nest goes.
    // enter: where it stands to place the nest. score: NestQuality rating. distance: from the Yukkuri.
    private record Plan(BlockPos stand, List<BlockPos> dig, BlockPos nest, BlockPos enter,
                        int score, double distance) {
    }

    private final YukkuriEntity mob;
    private final double speed;
    private Plan plan;
    private Phase phase;
    private int digIndex;
    private int timer;
    private int totalTicks;
    private int repathDelay;
    private int cooldown;
    private boolean done;

    public BuildNestGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private boolean canGrief() {
        return mob.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 100 + mob.getRandom().nextInt(100);

        if (mob.isBaby() || mob.hasNest() || mob.shouldStayHome()) {
            return false;
        }
        // Joining a pair, or adopting a nest that rates at least as well as a burrow it could dig, beats building
        if (mob.trySettle()) {
            return false;
        }
        if (mob.getHunger() < MIN_HUNGER || !canGrief()) {
            return false;
        }
        this.plan = findPlan();
        if (this.plan == null) {
            // Nothing it can actually build after all: take the best free nest it passed over
            mob.trySettle(false);
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !done && plan != null && totalTicks < TIME_LIMIT && canGrief()
                && !mob.hasNest() && !mob.shouldStayHome();
    }

    @Override
    public void start() {
        phase = Phase.WALK_TO_SITE;
        digIndex = 0;
        timer = 0;
        totalTicks = 0;
        repathDelay = 0;
        done = false;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        plan = null;
    }

    @Override
    public void tick() {
        totalTicks++;
        switch (phase) {
            case WALK_TO_SITE -> {
                if (isNear(plan.stand())) {
                    phase = plan.dig().isEmpty() ? Phase.PLACE : Phase.DIG;
                    timer = 0;
                } else {
                    walkTo(plan.stand());
                }
            }
            case DIG -> {
                mob.getNavigation().stop();
                BlockPos cell = plan.dig().get(digIndex);
                mob.getLookControl().setLookAt(cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5);
                if (++timer >= DIG_INTERVAL) {
                    timer = 0;
                    Level level = mob.level();
                    if (level.getBlockState(cell).is(BlockTags.DIRT)) {
                        level.destroyBlock(cell, false, mob); // dug out, nothing drops
                    }
                    digIndex++;
                    if (digIndex >= plan.dig().size()) {
                        phase = Phase.WALK_IN;
                    }
                }
            }
            case WALK_IN -> {
                if (isNear(plan.enter())) {
                    phase = Phase.PLACE;
                } else {
                    walkTo(plan.enter());
                }
            }
            case PLACE -> {
                placeNest();
                done = true;
            }
        }
    }

    private boolean isNear(BlockPos pos) {
        return mob.distanceToSqr(Vec3.atBottomCenterOf(pos)) <= REACH_DISTANCE_SQR;
    }

    private void walkTo(BlockPos pos) {
        if (--repathDelay <= 0) {
            repathDelay = 10;
            mob.walkTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, speed, 1);
        }
    }

    // Only places the nest if it will really count as one (covered, and not next to another nest).
    // Otherwise it would build, forget the nest straight away and build again.
    private void placeNest() {
        Level level = mob.level();
        BlockPos nest = plan.nest();

        boolean ok = level.getBlockState(nest).isAir()
                && level.getBlockState(nest.below()).isFaceSturdy(level, nest.below(), Direction.UP)
                && YukkuriEntity.isRoofed(level, nest)
                && mob.isNestSpotFree(level, nest)
                && mob.isFarEnoughFromNatal(nest);
        if (!ok) {
            cooldown = FAILED_COOLDOWN;
            return;
        }
        level.setBlock(nest, ModBlocks.YUKKURI_NEST.defaultBlockState(), 3);
        level.playSound(null, nest, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
        mob.setNestPos(nest);
    }

    // Collects every possible site with its quality score, then takes the best one that passes the
    // spacing and reachability checks.
    private Plan findPlan() {
        Level level = mob.level();
        BlockPos origin = mob.blockPosition();
        List<Plan> sites = new ArrayList<>();
        Set<BlockPos> ratedRooms = new HashSet<>(); // cells of covered rooms already rated, so each room counts once

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-SEARCH_RANGE, -SEARCH_HEIGHT, -SEARCH_RANGE),
                origin.offset(SEARCH_RANGE, SEARCH_HEIGHT, SEARCH_RANGE))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()
                    || !mob.isFarEnoughFromNatal(pos)) {
                continue;
            }
            if (!NestQuality.isSturdy(level, pos.below(), Direction.UP)) {
                continue; // nothing to stand on
            }

            double distance = pos.distSqr(origin);
            BlockPos spot = pos.immutable();

            if (YukkuriEntity.isRoofed(level, spot)) {
                // Already covered: rate the room it's in, and put the nest at the back of it
                if (ratedRooms.contains(spot)) {
                    continue;
                }
                EasyPlace room = EasyPlace.find(level, spot);
                ratedRooms.addAll(room.cells());
                BlockPos back = room.deepestCell();
                sites.add(new Plan(back, List.of(), back, back, room.score(), distance));
                continue;
            }

            // Open to the sky: is there a dirt hillside next to this spot to dig a burrow into?
            List<NestQuality.Burrow> burrows = new ArrayList<>();
            NestQuality.burrowsAt(level, spot, burrows);
            for (NestQuality.Burrow burrow : burrows) {
                sites.add(new Plan(spot, burrow.cells(), burrow.nest(), burrow.enter(), burrow.score(), distance));
            }
        }

        sites.sort(Comparator.comparingInt(Plan::score).reversed()
                .thenComparingDouble(Plan::distance));

        int tested = 0;
        for (Plan site : sites) {
            if (tested++ >= SITES_TO_TEST) {
                break;
            }
            if (mob.isNestSpotFree(level, site.nest()) && canReach(site.stand())) {
                return site;
            }
        }
        return null;
    }

    private boolean canReach(BlockPos pos) {
        Path path = mob.getNavigation().createPath(pos, 0);
        return path != null && path.canReach();
    }
}

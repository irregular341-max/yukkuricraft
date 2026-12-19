package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// A Yukkuri that needs to poop goes away from its home to do it (the sight of it, which is only bean paste, revolts
// them), squats for a moment, then drops it and feels better. A desperate one doesn't walk anywhere: it goes where it
// stands. If it can't find a place or can't get there in time, it goes where it is.
//
// The stress version (stressOnly) is for a Yukkuri that has just had something upsetting happen to it: it poops
// almost at once, right where it is, because it enjoys it and it forgets what upset it (see
// YukkuriEntity.isStressedToPoop). It is registered at a high priority so little gets in its way.
@SuppressWarnings("resource") // Level needs no closing
public class PoopGoal extends Goal {
    private static final int MIN_DISTANCE = 9;     // from home
    private static final int MAX_DISTANCE = 14;
    private static final int TRIES = 8;            // places it tries to find each time
    private static final int TRIP_LIMIT = 400;     // ticks it will spend getting there
    // The squat is the pooping animation (animation.yukkuri.pooping): 1.5 seconds. An upset one plays it QUICK_SPEED
    // times as fast, so it is over sooner. The bean paste drops at DROP_AT of the way through (the release).
    public static final int ANIMATION_TICKS = 30;
    public static final double QUICK_SPEED = 1.5;
    private static final double DROP_AT = 0.65;
    // The young (ako and ko) do the poo poo dance at their spot, right before they squat (animation.yukkuri.poopoo_dance, 4 seconds), or they are
    // constipated. An upset one does it QUICK_SPEED times as fast too.
    public static final int DANCE_TICKS = 80;
    private static final double ARRIVED_SQR = 2.25; // 1.5 blocks

    private final YukkuriEntity mob;
    private final double speed;
    private final boolean stressOnly;
    private boolean quick;
    private boolean dropped;
    private int cooldown;
    @Nullable
    private BlockPos spot;
    private int ticks;
    private int squat;
    private int dance;
    private int repathDelay;

    public PoopGoal(YukkuriEntity mob, double speed) {
        this(mob, speed, false);
    }

    // stressOnly: only for after an upsetting experience (right here, right away)
    public PoopGoal(YukkuriEntity mob, double speed, boolean stressOnly) {
        this.mob = mob;
        this.speed = speed;
        this.stressOnly = stressOnly;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = stressOnly ? 5 : 20;
        if (mob.isAntiEasy()) {
            return false;
        }
        if (stressOnly) {
            if (!mob.isStressedToPoop() || !mob.canPoopProperly()) {
                return false;
            }
            spot = mob.blockPosition();
            quick = true;
            return true;
        }
        quick = false;
        if (!mob.needsToPoop() || !mob.canPoopProperly() || !(mob.level() instanceof ServerLevel level)) {
            return false; // (one that can't poop properly is constipated: see canPoopProperly)
        }
        if (mob.isDesperateToPoop()) {
            spot = mob.blockPosition();
            return true;
        }
        if (mob.shouldStayHome()) {
            return false; // not now: it is wet or night, and it will have to hold it
        }
        spot = pickSpot(level);
        return spot != null;
    }

    // Somewhere a way off from home that it can walk to (or right here, if it has no home to keep clean)
    @Nullable
    private BlockPos pickSpot(ServerLevel level) {
        BlockPos home = mob.getHomePos();
        if (home == null) {
            return mob.blockPosition();
        }
        for (int i = 0; i < TRIES; i++) {
            double angle = mob.getRandom().nextDouble() * Math.PI * 2;
            int distance = MIN_DISTANCE + mob.getRandom().nextInt(MAX_DISTANCE - MIN_DISTANCE + 1);
            BlockPos column = home.offset((int) Math.round(Math.cos(angle) * distance), 0,
                    (int) Math.round(Math.sin(angle) * distance));
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (mob.isWithinLeash(ground) && level.getFluidState(ground).isEmpty()
                    && mob.getNavigation().createPath(ground, 1) != null) {
                return ground;
            }
        }
        return null;
    }

    @Override
    public boolean canContinueToUse() {
        // (once it has started squatting it finishes, even if it no longer needs to go)
        return spot != null && (quick || squat > 0 || dance > 0 || mob.needsToPoop());
    }

    @Override
    public void start() {
        ticks = 0;
        squat = 0;
        dance = 0;
        dropped = false;
        repathDelay = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        mob.setPoopPose(YukkuriEntity.POSE_NONE);
        squat = 0;
        dance = 0;
        spot = null;
    }

    @Override
    public void tick() {
        if (spot == null) {
            return;
        }
        ticks++;
        boolean there = mob.distanceToSqr(Vec3.atBottomCenterOf(spot)) <= ARRIVED_SQR
                || ticks >= TRIP_LIMIT; // out of time: here will do
        if (!there) {
            if (--repathDelay <= 0) {
                repathDelay = 10;
                mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, speed);
            }
            return;
        }
        mob.getNavigation().stop();
        if (mob.mustDance()) {
            // Once it is at its spot and just before it squats
            if (dance == 0) {
                mob.setPoopPose(quick ? YukkuriEntity.POSE_DANCE_QUICK : YukkuriEntity.POSE_DANCE);
            }
            dance++;
            if (dance >= (int) Math.round(quick ? DANCE_TICKS / QUICK_SPEED : DANCE_TICKS)) {
                mob.setDanced(true);
                mob.setPoopPose(YukkuriEntity.POSE_NONE);
                dance = 0;
            }
            return;
        }
        if (squat == 0) {
            mob.setPoopPose(quick ? YukkuriEntity.POSE_POOP_QUICK : YukkuriEntity.POSE_POOP);
        }
        int length = (int) Math.round(quick ? ANIMATION_TICKS / QUICK_SPEED : ANIMATION_TICKS);
        squat++;
        if (!dropped && squat >= length * DROP_AT) {
            dropped = true;
            mob.poop(quick); // at the release, partway through the animation
        }
        if (squat >= length) {
            spot = null; // the animation is over (stop() puts it back to standing)
        }
    }
}

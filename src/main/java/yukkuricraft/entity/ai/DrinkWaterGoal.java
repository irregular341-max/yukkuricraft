package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;

// An adult needs water to poop properly. When it is thirsty (or constipated) it walks to the edge of nearby water,
// without stepping in (water hurts them), and drinks until it has had enough.
@SuppressWarnings("resource") // Level needs no closing
public class DrinkWaterGoal extends Goal {
    private static final int RADIUS = 14;
    private static final int DEPTH = 3;           // how far below and above it looks for water
    private static final int CANDIDATES = 4;      // shores it tries a path to
    private static final int TRIP_LIMIT = 400;
    private static final float ENOUGH = 95.0f;
    private static final float PER_TICK = 0.3f;   // 6 a second
    private static final double ARRIVED_SQR = 2.25;

    private final YukkuriEntity mob;
    private final double speed;
    private int cooldown;
    @Nullable
    private BlockPos shore;   // where it stands
    @Nullable
    private BlockPos water;   // what it drinks
    private int ticks;
    private int repathDelay;

    public DrinkWaterGoal(YukkuriEntity mob, double speed) {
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
        cooldown = 40;
        if (!mob.wantsWater() || mob.shouldStayHome() || mob.isInWater() || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        return findShore(level);
    }

    // The nearest bank of water it can walk to
    private boolean findShore(ServerLevel level) {
        BlockPos origin = mob.blockPosition();
        java.util.List<BlockPos[]> found = new java.util.ArrayList<>(); // {shore, water}
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                for (int dy = -DEPTH; dy <= DEPTH; dy++) {
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (!level.getFluidState(cursor).is(FluidTags.WATER)) {
                        continue;
                    }
                    BlockPos waterPos = cursor.immutable();
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos stand = waterPos.relative(side);
                        if (isStandable(level, stand) && mob.isWithinLeash(stand)) {
                            found.add(new BlockPos[]{stand, waterPos});
                        }
                    }
                }
            }
        }
        found.sort(java.util.Comparator.comparingDouble(pair -> pair[0].distSqr(origin)));
        for (int i = 0; i < Math.min(CANDIDATES, found.size()); i++) {
            BlockPos[] pair = found.get(i);
            if (mob.getNavigation().createPath(pair[0], 1) != null) {
                shore = pair[0];
                water = pair[1];
                return true;
            }
        }
        return false;
    }

    // Dry, with room to stand and something under it
    private static boolean isStandable(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    @Override
    public boolean canContinueToUse() {
        return shore != null && mob.getHydration() < ENOUGH && !mob.shouldStayHome() && !mob.isInWater()
                && ticks < TRIP_LIMIT + 200;
    }

    @Override
    public void start() {
        ticks = 0;
        repathDelay = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        shore = null;
        water = null;
    }

    @Override
    public void tick() {
        if (shore == null || water == null) {
            return;
        }
        ticks++;
        if (mob.distanceToSqr(Vec3.atBottomCenterOf(shore)) > ARRIVED_SQR) {
            if (ticks >= TRIP_LIMIT) {
                shore = null; // it can't get there
                return;
            }
            if (--repathDelay <= 0) {
                repathDelay = 10;
                mob.getNavigation().moveTo(shore.getX() + 0.5, shore.getY(), shore.getZ() + 0.5, speed);
            }
            return;
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(water.getX() + 0.5, water.getY() + 0.5, water.getZ() + 0.5);
        mob.drink(PER_TICK);
        if (ticks % 10 == 0) {
            mob.playSound(SoundEvents.GENERIC_DRINK, 0.4f, 1.0f);
        }
    }
}

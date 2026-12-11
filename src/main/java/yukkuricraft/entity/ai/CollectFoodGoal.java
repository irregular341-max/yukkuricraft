package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import yukkuricraft.entity.YukkuriEntity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

// A well-fed adult with a nest picks up loose food lying around and carries it (in its "hand") to the nest.
// StoreFoodGoal then puts it in the nest's stash. Food already in a stash is left alone.
public class CollectFoodGoal extends Goal {
    private static final double SEARCH_RANGE = 10.0;
    private static final double SEARCH_HEIGHT = 3.0;
    private static final double PICKUP_DISTANCE_SQR = 2.25; // 1.5 blocks, squared
    private static final double MAX_NEST_DISTANCE = 24.0;   // don't wander further than this from the nest
    private static final int GIVE_UP_TICKS = 200;

    private final YukkuriEntity mob;
    private final double speed;
    private ItemEntity target;
    private int cooldown;
    private int repathDelay;
    private int chaseTicks;

    public CollectFoodGoal(YukkuriEntity mob, double speed) {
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

        if (!mob.wantsToStockUp() || mob.isCarryingFood() || mob.shouldStayHome()) {
            return false;
        }
        BlockPos nest = mob.getNestPos();
        Vec3 nestCenter = Vec3.atCenterOf(nest);

        List<ItemEntity> food = mob.level().getEntitiesOfClass(
                ItemEntity.class,
                mob.getBoundingBox().inflate(SEARCH_RANGE, SEARCH_HEIGHT, SEARCH_RANGE),
                item -> item.isAlive()
                        && !item.hasPickUpDelay()
                        && !YukkuriEntity.isStash(item)
                        && YukkuriEntity.hungerValue(item.getItem()) > 0
                        && mob.isWithinLeash(item.blockPosition()));

        if (food.isEmpty()) {
            return false;
        }
        this.target = mob.nearestReachable(food, 1);
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive() && !mob.isCarryingFood() && !mob.shouldStayHome() && chaseTicks < GIVE_UP_TICKS;
    }

    @Override
    public void start() {
        chaseTicks = 0;
        repathDelay = 0;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        target = null;
    }

    @Override
    public void tick() {
        chaseTicks++;
        mob.getLookControl().setLookAt(target, 30.0f, 30.0f);

        if (mob.distanceToSqr(target) <= PICKUP_DISTANCE_SQR) {
            pickUp();
            return;
        }
        if (--repathDelay <= 0) {
            repathDelay = 10;
            if (!mob.walkTo(target.getX(), target.getY(), target.getZ(), speed, 1)) {
                chaseTicks += 40; // no route any more: give up soon
            }
        }
    }

    private void pickUp() {
        mob.rememberFood(target.blockPosition());
        ItemStack stack = target.getItem();
        int amount = Math.min(stack.getCount(), mob.getCarryLimit());

        if (stack.getCount() <= amount) {
            target.discard();
        } else {
            target.setItem(stack.copyWithCount(stack.getCount() - amount));
        }
        mob.tryCarry(stack.copyWithCount(amount));
        mob.playSound(SoundEvents.ITEM_PICKUP, 0.5f, 1.0f);
        target = null;
    }
}

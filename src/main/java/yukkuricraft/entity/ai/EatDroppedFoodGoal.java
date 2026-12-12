package yukkuricraft.entity.ai;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import yukkuricraft.entity.YukkuriEntity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

// Finds edible items lying on the ground nearby, walks to one and eats a single item from it.
// What counts as edible is decided by YukkuriEntity.canEat (any food, plus the yukkuri_edible tag).
public class EatDroppedFoodGoal extends Goal {
    private static final double SEARCH_RANGE = 8.0;      // blocks sideways
    private static final double SEARCH_HEIGHT = 3.0;     // blocks up and down
    private static final double EAT_DISTANCE_SQR = 2.25; // 1.5 blocks, squared
    private static final int GIVE_UP_TICKS = 200;        // stop chasing after 10 seconds

    private final YukkuriEntity mob;
    private final double speed;
    private ItemEntity target;
    private int cooldown;
    private int repathDelay;
    private int chaseTicks;

    public EatDroppedFoodGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        // Only look every so often: searching for items every tick would waste performance
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 20;

        if (!mob.isHungry() || mob.isRainyWeather()) {
            return false;
        }

        // hasPickUpDelay: wait until a thrown item has landed instead of chasing it through the air
        List<ItemEntity> food = mob.level().getEntitiesOfClass(
                ItemEntity.class,
                mob.getBoundingBox().inflate(SEARCH_RANGE, SEARCH_HEIGHT, SEARCH_RANGE),
                item -> item.isAlive() && !item.hasPickUpDelay() && mob.canEat(item.getItem())
                        // the nest stash is for babies; adults only take from it when allowed, and leave
                        // the sweets unless they're starving
                        && (!YukkuriEntity.isStash(item) || mob.canEatStashItem(item.getItem()))
                        && mob.isWithinLeash(item.blockPosition()));

        if (food.isEmpty()) {
            return false;
        }
        this.target = mob.nearestReachable(food, 1);
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive() && mob.isHungry() && !mob.isRainyWeather() && chaseTicks < GIVE_UP_TICKS;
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

        if (mob.distanceToSqr(target) <= EAT_DISTANCE_SQR) {
            eat();
            return;
        }

        if (--repathDelay <= 0) {
            repathDelay = 10; // the item can roll or get kicked around, so re-aim now and then
            if (!mob.walkTo(target.getX(), target.getY(), target.getZ(), speed, 1)) {
                chaseTicks += 40; // no route any more: give up soon
            }
        }
    }

    private void eat() {
        ItemStack stack = target.getItem();

        if (mob.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack),
                    target.getX(), target.getY() + 0.2, target.getZ(), 8, 0.15, 0.1, 0.15, 0.05);
        }

        // Fills hunger and speeds up growth a little. It does not heal or start breeding.
        if (!YukkuriEntity.isStash(target)) {
            mob.rememberFood(target.blockPosition()); // the nest stash isn't a find
        }
        mob.eat(stack);

        // Take exactly one item from the stack
        if (stack.getCount() <= 1) {
            target.discard();
        } else {
            target.setItem(stack.copyWithCount(stack.getCount() - 1));
        }

        target = null; // goal ends; it starts again if there's more to eat and it's still hungry
    }
}

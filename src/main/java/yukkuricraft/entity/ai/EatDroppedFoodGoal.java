package yukkuricraft.entity.ai;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import yukkuricraft.entity.YukkuriEntity;

import java.util.EnumSet;
import java.util.List;

// Finds edible items lying on the ground nearby and walks to one. Near home (or when starving) it eats a single item;
// farther from its nest it picks the food up instead, to carry home and munch-munch there.
// What counts as edible is decided by YukkuriEntity.canEat (any food, plus the yukkuri_edible tag).
// Sweets are checked in the same sweep but they aren't food, they are a craving ("sweet-sweet"): a sweet is wanted
// even when full, goes first when there are both, and is always eaten on the spot, never carried home.
// The nest stash is separate: see EatStashGoal.
@SuppressWarnings("resource") // Level needs no closing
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

        if (mob.isRainyWeather()) {
            return false;
        }
        // Food only counts when hungry (or comfort-eating), and not when it already has some to take home (StoreFoodGoal goes first);
        // sweets always count
        boolean wantsFood = mob.wantsFood() && !(mob.isCarryingFood() && mob.prefersMunchAtHome());

        // hasPickUpDelay: wait until a thrown item has landed instead of chasing it through the air
        List<ItemEntity> food = mob.level().getEntitiesOfClass(
                ItemEntity.class,
                mob.getBoundingBox().inflate(SEARCH_RANGE, SEARCH_HEIGHT, SEARCH_RANGE),
                item -> item.isAlive() && !item.hasPickUpDelay()
                        && (mob.isSweet(item.getItem()) || (wantsFood && mob.canEat(item.getItem())))
                        && mob.isWithinLeash(item.blockPosition()));

        if (food.isEmpty()) {
            return false;
        }
        // Sweets first, then whatever else is closest (of the ones it likes best)
        List<ItemEntity> sweets = food.stream().filter(item -> mob.isSweet(item.getItem())).toList();
        this.target = sweets.isEmpty() ? null : mob.nearestReachable(mob.tastiest(sweets), 1);
        if (this.target == null) {
            this.target = mob.nearestReachable(mob.tastiest(food), 1);
        }
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive() && !mob.isRainyWeather() && chaseTicks < GIVE_UP_TICKS
                && (mob.wantsFood() || mob.isSweet(target.getItem()));
    }

    // Is it going after a sweet right now? (the gohei shows that as "Sweet-sweet")
    public boolean isAfterSweets() {
        return target != null && mob.isSweet(target.getItem());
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

        // Away from home and not starving: pick it up and carry it home to munch-munch there (see StoreFoodGoal)
        if (mob.prefersMunchAtHome() && !mob.isSweet(stack)) { // sweets are never carried, they are eaten right away
            int amount = Math.min(stack.getCount(), mob.getCarryLimit());
            if (mob.tryCarry(stack.copyWithCount(amount))) {
                mob.rememberFood(target.blockPosition());
                if (stack.getCount() <= amount) {
                    target.discard();
                } else {
                    target.setItem(stack.copyWithCount(stack.getCount() - amount));
                }
                mob.playSound(SoundEvents.ITEM_PICKUP, 0.5f, 1.0f);
                target = null;
                return;
            }
        }

        if (mob.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack),
                    target.getX(), target.getY() + 0.2, target.getZ(), 8, 0.15, 0.1, 0.15, 0.05);
        }

        // Fills hunger and speeds up growth a little. It does not heal or start breeding.
        mob.rememberFood(target.blockPosition());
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

package yukkuricraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.food.GrassQuality;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

// Two modes, set when the goal is created:
//  EAT (forage = false): a hungry Yukkuri walks to a nearby edible plant block (grass, flowers, crops,
//      sugar cane...), breaks it without dropping anything, and eats it. See YukkuriEntity.blockHungerValue.
//  FORAGE (forage = true): a well-fed adult with a nest harvests ripe crops, flowers and sugar cane, so they
//      drop as items, and breaks grass so it drops soft, firm and hard grass (see GrassQuality). CollectFoodGoal then
//      carries those to the nest stash. See YukkuriEntity.isForageable.
@SuppressWarnings("resource") // Level needs no closing
public class EatBlocksGoal extends Goal {
    // Set to true to print what the goal is doing to the console while you test, false when it works
    private static final boolean DEBUG = false;

    private static final int SEARCH_RANGE = 6;           // blocks sideways
    private static final int SEARCH_HEIGHT = 2;          // blocks up and down
    private static final double EAT_DISTANCE_SQR = 2.25; // 1.5 blocks, squared
    private static final int GIVE_UP_TICKS = 200;        // stop trying after 10 seconds

    private final YukkuriEntity mob;
    private final double speed;
    private final boolean forage;
    private BlockPos target;
    private int cooldown;
    private int repathDelay;
    private int chaseTicks;

    public EatBlocksGoal(YukkuriEntity mob, double speed, boolean forage) {
        this.mob = mob;
        this.speed = speed;
        this.forage = forage;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private boolean wanted() {
        if (mob.shouldStayHome()) {
            return false; // stay put while it rains, or at night
        }
        return forage ? (mob.wantsToStockUp() && !mob.isCarryingFood()) : mob.isHungry();
    }

    @Override
    public boolean canUse() {
        // Scanning blocks is the expensive part, so only do it every couple of seconds
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 40 + mob.getRandom().nextInt(20);

        boolean wanted = wanted();
        boolean griefing = mob.canGrief();
        BlockPos found = (wanted && griefing) ? findFood() : null;

        if (DEBUG) {
            System.out.println("[EatBlocksGoal " + (forage ? "forage" : "eat") + "] hunger=" + mob.getHunger()
                    + " wanted=" + wanted + " mobGriefing=" + griefing + " found=" + found);
        }

        this.target = found;
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null
                && wanted()
                && mob.canGrief()
                && isEdible(mob.level(), target)
                && chaseTicks < GIVE_UP_TICKS;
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
        double x = target.getX() + 0.5;
        double y = target.getY() + 0.5;
        double z = target.getZ() + 0.5;
        mob.getLookControl().setLookAt(x, y, z);

        if (mob.distanceToSqr(x, y, z) <= EAT_DISTANCE_SQR) {
            eat();
            return;
        }

        if (--repathDelay <= 0) {
            repathDelay = 10;
            if (!mob.walkTo(x, y, z, speed, 1)) {
                chaseTicks += 40; // no route any more: give up soon
            }
        }
    }

    private void eat() {
        Level level = mob.level();
        BlockState state = level.getBlockState(target);

        if (forage) {
            if (YukkuriEntity.isGrass(state)) {
                // Grass drops several items, soft, firm or hard by how soft that patch is (see GrassQuality). They
                // lie where it grew, and CollectFoodGoal carries them to the nest like any other food.
                BlockPos base = GrassQuality.base(level, target);
                List<ItemStack> drops = GrassQuality.drops(level, base, mob.getRandom());
                level.destroyBlock(target, false, mob);
                for (ItemStack drop : drops) {
                    Block.popResource(level, base, drop);
                }
            } else {
                // true = drops its items, which CollectFoodGoal picks up and carries to the nest
                level.destroyBlock(target, true, mob);
            }
        } else {
            if (mob.prefersMunchAtHome() && YukkuriEntity.isForageable(state) && !YukkuriEntity.isGrass(state)) {
                // Far from home and not starving: harvest it so it drops as food, which EatDroppedFoodGoal
                // then picks up and carries home to munch-munch there
                level.destroyBlock(target, true, mob);
            } else {
                // false = no item drops: it's eaten, not harvested
                level.destroyBlock(target, false, mob);
                mob.eatBlock(state, target);
            }
        }
        mob.rememberFood(target); // remember where this was, to come back to
        target = null; // goal ends; it starts again if it still wants more
    }

    // Finds the nearest edible block that the Yukkuri can actually walk to
    private BlockPos findFood() {
        Level level = mob.level();
        BlockPos origin = mob.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-SEARCH_RANGE, -SEARCH_HEIGHT, -SEARCH_RANGE),
                origin.offset(SEARCH_RANGE, SEARCH_HEIGHT, SEARCH_RANGE))) {
            if (isEdible(level, pos)) {
                candidates.add(pos.immutable()); // betweenClosed reuses one mutable position, so copy it
            }
        }

        candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        int tested = 0;
        for (BlockPos candidate : candidates) {
            if (tested++ >= 5) {
                break; // checking a route costs something, so only try the closest few
            }
            if (mob.canWalkTo(candidate, 1)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean isEdible(Level level, BlockPos pos) {
        if (!level.isLoaded(pos) || !mob.isWithinLeash(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (forage ? !YukkuriEntity.isForageable(state) : !mob.canEatBlock(state)) {
            return false;
        }
        // Sugar cane: only take the top piece and leave the bottom one so it grows back
        if (state.is(Blocks.SUGAR_CANE)) {
            return level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE)
                    && !level.getBlockState(pos.above()).is(Blocks.SUGAR_CANE);
        }
        return true;
    }
}

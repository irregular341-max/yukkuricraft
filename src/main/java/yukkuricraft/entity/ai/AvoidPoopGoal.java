package yukkuricraft.entity.ai;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.registry.ModItems;
import yukkuricraft.entity.YukkuriEntity;

import java.util.Comparator;
import java.util.EnumSet;

// Bean paste lying about revolts a Yukkuri (see EasyConditions.REVOLTED), so when it finds itself near some it walks
// away until it is a good way off. Its own poop included: it goes somewhere else to do it and then leaves it.
@SuppressWarnings("resource") // Level needs no closing
public class AvoidPoopGoal extends Goal {
    private static final double TOO_CLOSE = 4.0;   // blocks: it starts moving away
    private static final double FAR_ENOUGH = 7.0;  // ...and stops here
    private static final int GIVE_UP = 100;        // ticks

    private final YukkuriEntity mob;
    private final double speed;
    private int cooldown;
    @Nullable
    private Vec3 pile;
    private int ticks;

    public AvoidPoopGoal(YukkuriEntity mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = 10;
        pile = nearestPile();
        return pile != null;
    }

    @Nullable
    private Vec3 nearestPile() {
        return mob.level().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(TOO_CLOSE),
                        item -> item.getItem().is(ModItems.BEAN_PASTE)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr))
                .map(ItemEntity::position).orElse(null);
    }

    @Override
    public boolean canContinueToUse() {
        return pile != null && ticks < GIVE_UP && mob.distanceToSqr(pile) < FAR_ENOUGH * FAR_ENOUGH;
    }

    @Override
    public void start() {
        ticks = 0;
        walkAway();
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        pile = null;
    }

    @Override
    public void tick() {
        ticks++;
        if (mob.getNavigation().isDone()) {
            walkAway(); // not there yet: another try
        }
    }

    // Somewhere on the far side of where it is, away from the pile
    private void walkAway() {
        if (pile == null) {
            return;
        }
        Vec3 target = DefaultRandomPos.getPosAway(mob, 10, 4, pile);
        if (target != null) {
            mob.getNavigation().moveTo(target.x, target.y, target.z, speed);
        }
    }
}

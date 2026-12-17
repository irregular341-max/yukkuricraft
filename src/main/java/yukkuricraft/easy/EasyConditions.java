package yukkuricraft.easy;

import net.minecraft.core.BlockPos;
import yukkuricraft.entity.YukkuriEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToDoubleFunction;

// What is true of a Yukkuri right now that makes it easier or less easy: a full stomach, a roof in the rain, being at
// home with its family. Each one is a term worth some points (negative or positive) that the easy meter adds up every
// second to get its target. Nothing is stored: they are worked out fresh from the situation.
//
// To add one, add a line here (or call EasyConditions.register from the feature's own code):
//     public static final Condition DIRTY = register("dirty", "Dirty", y -> -10 * y.getDirtiness());
// A term that is 0 is not shown. Keep each one to about -30 to +15, so no single thing decides it all: the target is
// the lineage baseline plus every term, kept between 0 and 100.
public final class EasyConditions {
    public record Condition(String id, String label, ToDoubleFunction<YukkuriEntity> points) {
    }

    private static final List<Condition> ALL = new ArrayList<>();

    // Empty at -30, neutral at about two thirds full, +15 when full
    public static final Condition STOMACH = register("stomach", "Stomach",
            y -> -30.0 + 45.0 * y.getFullness());

    // Being rained on is miserable (it is the roof that makes a Yukkuri easy, not the weather going away)
    public static final Condition WEATHER = register("weather", "Rained on",
            y -> y.isInRain() ? -20.0 : 0.0);

    // Near the nest it belongs to
    public static final Condition HOME = register("home", "At home",
            y -> isNearHome(y) ? 7.0 : 0.0);

    // Family close by: its mate and the others who share its nest, 5 each up to 10
    public static final Condition FAMILY = register("family", "Family nearby",
            y -> Math.min(10, 5 * countFamilyNear(y)));

    private static final double HOME_RADIUS = 8.0;
    private static final double FAMILY_RADIUS = 10.0;

    private EasyConditions() {
    }

    public static Condition register(String id, String label, ToDoubleFunction<YukkuriEntity> points) {
        Condition condition = new Condition(id, label, points);
        ALL.add(condition);
        return condition;
    }

    public static List<Condition> all() {
        return Collections.unmodifiableList(ALL);
    }

    private static boolean isNearHome(YukkuriEntity yukkuri) {
        BlockPos home = yukkuri.getHomePos();
        return home != null && home.distSqr(yukkuri.blockPosition()) <= HOME_RADIUS * HOME_RADIUS;
    }

    private static int countFamilyNear(YukkuriEntity yukkuri) {
        BlockPos home = yukkuri.getHomePos();
        if (home == null) {
            return 0;
        }
        int count = 0;
        for (YukkuriEntity other : yukkuri.level().getEntitiesOfClass(YukkuriEntity.class,
                yukkuri.getBoundingBox().inflate(FAMILY_RADIUS), e -> e != yukkuri && e.isAlive())) {
            if (home.equals(other.getHomePos())) {
                count++;
            }
        }
        return count;
    }
}

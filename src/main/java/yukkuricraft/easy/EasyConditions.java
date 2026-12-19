package yukkuricraft.easy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.nest.EasyPlace;
import yukkuricraft.registry.ModItems;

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

    // (declared first: the conditions below use them)
    private static final int QUALITY_NEUTRAL = 15; // a score this good is neither a joy nor a worry
    private static final int QUALITY_DIVISOR = 2;
    private static final int QUALITY_MIN = -8;
    private static final int QUALITY_MAX = 10;     // a perfect plank room is 27, +8 for size, +2 for one entrance
    private static final int OPEN_MALUS = 15;      // open space (no real room at all)
    private static final int EXTRA_OPENING_MALUS = 5;
    private static final int OPEN_RADIUS = 2;         // blocks from an open home that still count as being in it
    private static final double MESS_RADIUS = 5.0;
    private static final int MESS_MALUS = 4;
    private static final int MAX_MESS_MALUS = 12;
    private static final double HOME_RADIUS = 8.0;
    private static final double FAMILY_RADIUS = 10.0;
    private static final double CONSTIPATED_MALUS = 10.0;
    private static final double CLEAN_UNTIL = 20.0; // dirt up to here goes unnoticed
    private static final double DIRT_MALUS = 15.0;   // at filthy

    // Empty at -30, neutral at about two thirds full, +15 when full
    public static final Condition STOMACH = register("stomach", "Stomach",
            y -> -30.0 + 45.0 * y.getFullness());

    // Being rained on is miserable (it is the roof that makes a Yukkuri easy, not the weather going away)
    public static final Condition WEATHER = register("weather", "Rained on",
            y -> y.isInRain() ? -20.0 : 0.0);

    // Near the nest it belongs to
    public static final Condition HOME = register("home", "At home",
            y -> isNearHome(y) ? 7.0 : 0.0);

    // How good its easy place is (the room around its nest, see EasyPlace): a snug plank room is a joy, a bare
    // burrow is about neutral, and a poor one is a worry. Counted while it is near home.
    public static final Condition EASY_PLACE = register("easy_place", "Easy place quality", y -> {
        EasyPlace place = nearbyHomePlace(y);
        if (place == null || place.exits().isEmpty() && !place.tooOpen()) {
            return 0.0; // no home near, or one nobody can get into (rated 0 for that, not for being poor)
        }
        return Math.clamp((place.score() - QUALITY_NEUTRAL) / QUALITY_DIVISOR, QUALITY_MIN, QUALITY_MAX);
    });

    // A malus when the home isn't walled in: open space, or more than one way in (every extra opening counts). Only
    // while it is inside the easy place itself (the room's own cells), or close to the nest block if the home is open
    // space with no room around it to be inside of.
    public static final Condition NOT_WALLED_IN = register("not_walled_in", "Not walled in", y -> {
        EasyPlace place = y.getHomePlace();
        if (place == null || !isInside(y, place)) {
            return 0.0;
        }
        if (place.tooOpen()) {
            return -OPEN_MALUS;
        }
        return -Math.min(OPEN_MALUS, EXTRA_OPENING_MALUS * Math.max(0, place.exits().size() - 1));
    });

    // Needing to poop: nothing at first, then more and more uncomfortable the longer it holds it
    public static final Condition NEEDS_TO_POOP = register("needs_to_poop", "Needs to poop",
            y -> -15.0 * Math.clamp(y.getBowelUrge() - 0.5f, 0.0f, 1.0f));

    // Dirt: unnoticed up to 20, then more and more miserable, -15 when filthy
    public static final Condition DIRTY = register("dirty", "Dirty",
            y -> -DIRT_MALUS * Math.clamp((y.getDirt() - CLEAN_UNTIL) / (YukkuriEntity.MAX_DIRT - CLEAN_UNTIL), 0.0, 1.0));

    // Having to go and not being able to (too dry, or no parent near to do the poo poo dance with)
    public static final Condition CONSTIPATED = register("constipated", "Constipated",
            y -> y.isConstipated() ? -CONSTIPATED_MALUS : 0.0);

    // Bean paste lying about (someone's poop, or what is left of a dead Yukkuri) revolts them: it is their own insides,
    // out where anyone can see it. -4 for each pile near it, up to -12.
    public static final Condition REVOLTED = register("revolted", "Revolted by bean paste", y -> {
        int piles = y.level().getEntitiesOfClass(ItemEntity.class, y.getBoundingBox().inflate(MESS_RADIUS),
                item -> item.getItem().is(ModItems.BEAN_PASTE)).size();
        return -Math.min(MAX_MESS_MALUS, MESS_MALUS * piles);
    });

    // Family close by: its mate and the others who share its nest, 5 each up to 10
    public static final Condition FAMILY = register("family", "Family nearby",
            y -> Math.min(10, 5 * countFamilyNear(y)));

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

    // The room around its home, if it is near it
    @Nullable
    private static EasyPlace nearbyHomePlace(YukkuriEntity yukkuri) {
        return isNearHome(yukkuri) ? yukkuri.getHomePlace() : null;
    }

    // Is it standing in one of the place's cells (up to a block above or below, for hopping)? An open place has just
    // the one cell and no walls around it, so being within OPEN_RADIUS blocks of it counts instead.
    private static boolean isInside(YukkuriEntity yukkuri, EasyPlace place) {
        BlockPos at = yukkuri.blockPosition();
        for (BlockPos cell : place.cells()) {
            int dx = Math.abs(cell.getX() - at.getX());
            int dz = Math.abs(cell.getZ() - at.getZ());
            int dy = Math.abs(cell.getY() - at.getY());
            if (place.tooOpen() ? dx <= OPEN_RADIUS && dz <= OPEN_RADIUS && dy <= 1 : dx == 0 && dz == 0 && dy <= 1) {
                return true;
            }
        }
        return false;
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

package yukkuricraft.lineage;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Every inherited stat, in one place. To add one, add a line here:
//
//     public static final LineageStat HUMOUR = register("humour", "Sense of humour", 0.0f, 1.0f, 0.5f, 0.05f, 2,
//             "dry", "average", "silly");
//
// That is all. Yukkuri get it with the species' default (or a value you set for a species in YukkuriType),
// children inherit it from their parents with a little drift, it is saved, old saves that don't have it yet get the
// default, and it shows in the gohei's Lineage tab. Read it with yukkuri.getStat(LineageStats.HUMOUR).
//
// Arguments: id (saved, never rename it), display name, lowest, highest, default, mutation (how far a child can
// drift from its parents), decimals to show, and a word each for the low, middle and high third of the range.
public final class LineageStats {
    private static final List<LineageStat> ALL = new ArrayList<>();

    // How sweet its saliva is, which sweetens the dango it chews: 0 (bitter) to 1 (sweet)
    public static final LineageStat SALIVA_SWEETNESS = register("saliva_sweetness", "Saliva sweetness",
            0.0f, 1.0f, 0.5f, 0.06f, 2, "bitter", "plain", "sweet");

    // How fast fear of humans builds, including fear taught by parents: 0.5 (bold) to 1.5 (timid)
    public static final LineageStat FEAR_SENSITIVITY = register("fear_sensitivity", "Fear sensitivity",
            0.5f, 1.5f, 1.0f, 0.06f, 2, "bold", "average", "timid");

    // How much sweets lower its fear: 0.5 (guarded) to 1.5 (trusting)
    public static final LineageStat TRUST = register("trust", "Trust",
            0.5f, 1.5f, 1.0f, 0.06f, 2, "guarded", "average", "trusting");

    // How readily it blames its spouse when it is uneasy: 0 (forgiving) to 1 (blames)
    public static final LineageStat BLAME_TENDENCY = register("blame_tendency", "Blame tendency",
            0.0f, 1.0f, 0.3f, 0.06f, 2, "forgiving", "average", "blames");

    // Who takes the male role in a pair: 0 to 1, the higher one leads
    public static final LineageStat MALENESS = register("maleness", "Maleness rating",
            0.0f, 1.0f, 0.5f, 0.08f, 2, "low", "average", "high");

    // How fast its easy meter climbs and falls (per second, see the easy meter design): 0.03 (slow) to 0.15 (fast)
    public static final LineageStat EASY_RISE_RATE = register("easy_rise_rate", "Easy rise rate",
            0.03f, 0.15f, 0.05f, 0.006f, 3, "slow", "average", "fast");
    public static final LineageStat EASY_FALL_RATE = register("easy_fall_rate", "Easy fall rate",
            0.03f, 0.15f, 0.12f, 0.006f, 3, "slow", "average", "fast");

    // Where its easy settles when nothing is helping or hurting (0 to 100): a gloomy one starts lower
    public static final LineageStat EASY_BASELINE = register("easy_baseline", "Easy baseline",
            30.0f, 70.0f, 50.0f, 3.0f, 0, "gloomy", "average", "cheerful");

    // Below this much easy (0 to 100) it eats even when it isn't hungry: a low number rarely overeats
    public static final LineageStat OVEREATING_THRESHOLD = register("overeating_threshold", "Overeating threshold",
            5.0f, 60.0f, 30.0f, 3.0f, 0, "restrained", "average", "gluttonous");

    // What it likes to eat, from -1 (dislikes) to 1 (loves). Inherited, so a herd's taste runs in the family.
    // A Yukkuri likes sweetness in general (the sweet tooth), and each kind of food (see Flavor) on its own.
    public static final LineageStat LIKES_SWEET = register("likes_sweet", "Sweet tooth",
            -1.0f, 1.0f, 0.5f, 0.2f, 2, "dislikes", "neutral", "loves");
    public static final LineageStat LIKES_FRUIT = register("likes_fruit", "Fruit",
            -1.0f, 1.0f, 0.0f, 0.2f, 2, "dislikes", "neutral", "loves");
    public static final LineageStat LIKES_GRAIN = register("likes_grain", "Bread and grain",
            -1.0f, 1.0f, 0.0f, 0.2f, 2, "dislikes", "neutral", "loves");
    public static final LineageStat LIKES_VEGETABLE = register("likes_vegetable", "Vegetables",
            -1.0f, 1.0f, 0.0f, 0.2f, 2, "dislikes", "neutral", "loves");
    public static final LineageStat LIKES_GRASS = register("likes_grass", "Grass and plants",
            -1.0f, 1.0f, 0.0f, 0.2f, 2, "dislikes", "neutral", "loves");

    private LineageStats() {
    }

    private static LineageStat register(String id, String name, float min, float max, float defaultValue,
                                        float mutation, int decimals, String low, String middle, String high) {
        LineageStat stat = new LineageStat(id, name, min, max, defaultValue, mutation, decimals, low, middle, high);
        stat.index = ALL.size();
        ALL.add(stat);
        return stat;
    }

    public static List<LineageStat> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static int count() {
        return ALL.size();
    }

    @Nullable
    public static LineageStat byId(String id) {
        for (LineageStat stat : ALL) {
            if (stat.id().equals(id)) {
                return stat;
            }
        }
        return null;
    }
}

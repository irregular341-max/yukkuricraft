package yukkuricraft.food;

import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.lineage.LineageStats;

// How a Yukkuri takes a bite: how good or bad it tastes to this one, and what it does to its tongue.
//
// A tongue goes from 0 (tough, unspoiled) to 100 (spoiled). Sweet food spoils it, and a spoiled tongue enjoys
// sweets more and hates bitter food more, so a Yukkuri raised on treats is picky and easy to buy with more of them.
// Bitter food (grass) slowly toughens it again. Babies' tongues change twice as fast.
public final class Taste {
    public static final float MAX_SPOILAGE = 100.0f;

    private static final float SPOIL_PER_SWEETNESS = 0.3f;   // a cake slice (30) spoils a tongue by 9
    private static final float TOUGHEN_PER_BITTERNESS = 0.2f; // a bite of grass (4) toughens it by 0.8
    private static final float BABY_FACTOR = 2.0f;
    // Human food is loved by every Yukkuri, whatever its tastes: more than a cake's sweetness does for a plain tongue,
    // and more than any one liked kind of natural food (at most +0.5)
    public static final float HUMAN_FOOD_BONUS = 1.5f;

    private Taste() {
    }

    // How much better (or worse) than plain this food tastes to this Yukkuri, as it is now: about -3 to +5.
    // It is on top of what eating already gives (the meal itself and sweetness, see EasyModifiers.ATE), so it only
    // counts what the Yukkuri's own tongue and taste add: a spoiled tongue and a sweet tooth enjoy sweets more,
    // a spoiled tongue hates bitterness more, and a liked (or disliked) kind of food adds (or takes) up to half.
    public static float judge(YukkuriEntity yukkuri, FoodValue food) {
        float spoilage = yukkuri.getTongueSpoilage();
        float taste = food.sweetness() / 15.0f
                * (spoilage / MAX_SPOILAGE + 0.5f * yukkuri.getStat(LineageStats.LIKES_SWEET));
        taste -= food.bitterness() / 10.0f * (1.0f + spoilage / 50.0f);
        if (food.flavor() != null) {
            taste += 0.5f * yukkuri.getStat(food.flavor().preference());
        }
        if (food.human()) {
            taste += HUMAN_FOOD_BONUS; // (never bitter or salty: YukkuriFoods doesn't count those as human food)
        }
        return taste;
    }

    // How much a bite changes the tongue: sweet food spoils it, bitter food toughens it (negative)
    public static float spoilageChange(FoodValue food, boolean baby) {
        float change = food.sweetness() * SPOIL_PER_SWEETNESS - food.bitterness() * TOUGHEN_PER_BITTERNESS;
        return baby ? change * BABY_FACTOR : change;
    }

    // A word for how spoiled a tongue is
    public static String describe(float spoilage) {
        if (spoilage < 15.0f) {
            return "tough";
        }
        return spoilage < 40.0f ? "normal" : spoilage < 70.0f ? "picky" : "spoiled";
    }
}

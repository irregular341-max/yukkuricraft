package yukkuricraft.food;

import yukkuricraft.lineage.LineageStat;
import yukkuricraft.lineage.LineageStats;

// The kinds of food a Yukkuri can like or dislike. Each has an inherited preference (a lineage stat), so a herd's
// taste runs in the family. Sweetness is separate: it is a number on the food, and the sweet tooth is its own stat.
//
// To add a kind: add a stat in LineageStats (LIKES_MEAT, say), add a line here, and give foods that flavor in
// YukkuriFoods. Nothing else changes: the gohei shows it, babies inherit it, and the taste rules use it.
public enum Flavor {
    FRUIT("fruit", LineageStats.LIKES_FRUIT),
    GRAIN("bread and grain", LineageStats.LIKES_GRAIN),
    VEGETABLE("vegetables", LineageStats.LIKES_VEGETABLE),
    GRASS("grass and plants", LineageStats.LIKES_GRASS);

    private final String label;
    private final LineageStat preference;

    Flavor(String label, LineageStat preference) {
        this.label = label;
        this.preference = preference;
    }

    public String label() {
        return this.label;
    }

    // The inherited stat that says how much a Yukkuri likes this kind
    public LineageStat preference() {
        return this.preference;
    }
}

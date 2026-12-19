package yukkuricraft.food;

import org.jetbrains.annotations.Nullable;

// What eating one thing does for a Yukkuri: how much hunger it fills (the bar is 0 to 20), how sweet it is (0 for
// anything plain; a cake slice is about 30), how bitter it is (0 for most things; about 4 for grass) and what kind
// of food it is, if it is one that can be liked or disliked (see Flavor).
//
// Sweetness and bitterness are what spoil or toughen a tongue, and what it likes or hates (see Taste).
//
// human: it is human food (bread, cake, stew: something people made, not something found in nature). Every Yukkuri
// loves it, more than anything it could find outside, unless it is bitter or salty (see Taste and YukkuriFoods).
public record FoodValue(int hunger, int sweetness, int bitterness, @Nullable Flavor flavor, boolean human) {
    public static final FoodValue NONE = new FoodValue(0, 0);

    // A food with no particular taste beyond its sweetness
    public FoodValue(int hunger, int sweetness) {
        this(hunger, sweetness, 0, null);
    }

    public FoodValue(int hunger, int sweetness, int bitterness, @Nullable Flavor flavor) {
        this(hunger, sweetness, bitterness, flavor, false);
    }

    public FoodValue withHuman(boolean human) {
        return human == this.human ? this : new FoodValue(this.hunger, this.sweetness, this.bitterness, this.flavor, human);
    }

    public boolean isFood() {
        return this.hunger > 0;
    }
}

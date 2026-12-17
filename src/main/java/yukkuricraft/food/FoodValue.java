package yukkuricraft.food;

// What eating one thing does for a Yukkuri: how much hunger it fills (the bar is 0 to 20) and how sweet it is (0 for
// anything plain; a cake slice is about 30). Sweetness is what pleases it and what wins back a scared one. Later food
// features (flavors, tongue spoilage) add their numbers here.
public record FoodValue(int hunger, int sweetness) {
    public static final FoodValue NONE = new FoodValue(0, 0);

    public boolean isFood() {
        return this.hunger > 0;
    }
}

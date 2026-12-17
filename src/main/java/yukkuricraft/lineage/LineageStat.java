package yukkuricraft.lineage;

import java.util.Locale;

// One inherited number: what it is called, the range it lives in, where a Yukkuri starts, and how far it can drift
// when it is passed on. Stats are defined in LineageStats (one line each); everything else (saving, inheriting,
// the gohei's Lineage tab) works for a new stat with no further change.
public final class LineageStat {
    private final String id;
    private final String name;
    private final float min;
    private final float max;
    private final float defaultValue;
    private final float mutation;
    private final int decimals;
    private final String[] words; // what the low, middle and high thirds of the range are called
    int index = -1;               // its place in a Lineage's values, set when it is registered

    LineageStat(String id, String name, float min, float max, float defaultValue, float mutation, int decimals,
                String low, String middle, String high) {
        this.id = id;
        this.name = name;
        this.min = min;
        this.max = max;
        this.defaultValue = defaultValue;
        this.mutation = mutation;
        this.decimals = decimals;
        this.words = new String[]{low, middle, high};
    }

    // Saved under this name, so never rename one that is in a released version (add a new stat instead)
    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public float min() {
        return min;
    }

    public float max() {
        return max;
    }

    // What a species with no value of its own for this stat starts at
    public float defaultValue() {
        return defaultValue;
    }

    // How far (one standard deviation) a child's value drifts from what its parents give it
    public float mutation() {
        return mutation;
    }

    public int index() {
        return index;
    }

    public float clamp(float value) {
        return Math.clamp(value, min, max);
    }

    // Where the value sits in its range: 0 at the bottom, 1 at the top
    public float fraction(float value) {
        return max > min ? Math.clamp((value - min) / (max - min), 0.0f, 1.0f) : 0.0f;
    }

    // "0.62, sweet": the number, and a word for the third of the range it is in
    public String describe(float value) {
        float fraction = fraction(value);
        String word = words[fraction < 1.0f / 3.0f ? 0 : fraction < 2.0f / 3.0f ? 1 : 2];
        return String.format(Locale.ROOT, "%." + decimals + "f, %s", value, word);
    }
}

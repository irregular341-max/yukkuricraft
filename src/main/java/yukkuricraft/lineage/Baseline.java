package yukkuricraft.lineage;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

// The stats a species starts from where they differ from the default: what a wild Yukkuri of it is born with, and
// what its descendants drift away from. A species lists only what is special about it:
//
//     new Baseline().set(LineageStats.TRUST, 1.2f).set(LineageStats.SALIVA_SWEETNESS, 0.7f)
//
// A subspecies starts from its parent species' baseline and overrides only what differs (see YukkuriType).
public final class Baseline {
    private final Map<LineageStat, Float> values = new HashMap<>();

    public Baseline set(LineageStat stat, float value) {
        values.put(stat, stat.clamp(value));
        return this;
    }

    @Nullable
    public Float get(LineageStat stat) {
        return values.get(stat);
    }
}

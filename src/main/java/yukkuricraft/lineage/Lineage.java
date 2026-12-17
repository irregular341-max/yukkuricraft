package yukkuricraft.lineage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.YukkuriType;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

// What a Yukkuri's paste carries from its parents (its "paste lineage"): the inherited stats (see LineageStats),
// where it comes from (which species, in what mix), who its parents were and how many generations back it goes.
//  - A wild Yukkuri is a founder: its species' baseline, with a little variety.
//  - A baby takes each stat from a random mix of its parents' two values, plus a little drift (the stat's mutation).
//    A hybrid or subspecies needs nothing special: its parents' stats simply blend.
//  - It is saved by stat id, so adding a stat later gives old Yukkuri the species' default for it, and removing one
//    is harmless.
public final class Lineage {
    // A parent as the baby sees it. The id can be missing (a parent that was never saved as one).
    public record Parent(@Nullable UUID id, YukkuriType species, Lineage lineage) {
    }

    private final float[] values = new float[LineageStats.count()];
    private final Map<YukkuriType, Float> ancestry = new EnumMap<>(YukkuriType.class); // how much of each species
    @Nullable
    private UUID motherId;
    @Nullable
    private UUID fatherId;
    private int generation;

    private Lineage() {
    }

    // A Yukkuri from nowhere (natural spawns, spawn eggs): its species' baseline, with some variety
    public static Lineage founder(YukkuriType species, RandomSource random) {
        Lineage lineage = new Lineage();
        for (LineageStat stat : LineageStats.all()) {
            float value = species.baseline(stat) + (float) random.nextGaussian() * stat.mutation();
            lineage.values[stat.index()] = stat.clamp(value);
        }
        lineage.ancestry.put(species, 1.0f);
        return lineage;
    }

    // A baby of two parents
    public static Lineage inherit(Parent mother, Parent father, RandomSource random) {
        Lineage lineage = new Lineage();
        for (LineageStat stat : LineageStats.all()) {
            float fromMother = mother.lineage().get(stat);
            float fromFather = father.lineage().get(stat);
            float mix = random.nextFloat(); // how much of the mother's value
            float value = fromMother * mix + fromFather * (1.0f - mix) + (float) random.nextGaussian() * stat.mutation();
            lineage.values[stat.index()] = stat.clamp(value);
        }
        for (YukkuriType species : YukkuriType.values()) {
            float share = (mother.lineage().ancestryOf(species) + father.lineage().ancestryOf(species)) / 2.0f;
            if (share > 0.0f) {
                lineage.ancestry.put(species, share);
            }
        }
        lineage.motherId = mother.id();
        lineage.fatherId = father.id();
        lineage.generation = Math.max(mother.lineage().generation, father.lineage().generation) + 1;
        return lineage;
    }

    public float get(LineageStat stat) {
        return values[stat.index()];
    }

    // For commands, tests and effects that change a stat for good
    public void set(LineageStat stat, float value) {
        values[stat.index()] = stat.clamp(value);
    }

    // How much of its paste comes from this species, 0 to 1 (a hybrid of two is half and half)
    public float ancestryOf(YukkuriType species) {
        return ancestry.getOrDefault(species, 0.0f);
    }

    public Map<YukkuriType, Float> ancestry() {
        return ancestry;
    }

    public int generation() {
        return generation;
    }

    @Nullable
    public UUID motherId() {
        return motherId;
    }

    @Nullable
    public UUID fatherId() {
        return fatherId;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag stats = new CompoundTag();
        for (LineageStat stat : LineageStats.all()) {
            stats.putFloat(stat.id(), values[stat.index()]);
        }
        tag.put("Stats", stats);
        CompoundTag mix = new CompoundTag();
        ancestry.forEach((species, share) -> mix.putFloat(species.getName(), share));
        tag.put("Ancestry", mix);
        if (motherId != null) {
            tag.putUUID("Mother", motherId);
        }
        if (fatherId != null) {
            tag.putUUID("Father", fatherId);
        }
        tag.putInt("Generation", generation);
        return tag;
    }

    // Anything the save doesn't have (a stat added since, an old Yukkuri) is the species' default
    public static Lineage load(CompoundTag tag, YukkuriType species) {
        Lineage lineage = new Lineage();
        CompoundTag stats = tag.getCompound("Stats");
        for (LineageStat stat : LineageStats.all()) {
            lineage.values[stat.index()] = stats.contains(stat.id())
                    ? stat.clamp(stats.getFloat(stat.id())) : species.baseline(stat);
        }
        CompoundTag mix = tag.getCompound("Ancestry");
        for (YukkuriType type : YukkuriType.values()) {
            if (mix.contains(type.getName())) {
                lineage.ancestry.put(type, mix.getFloat(type.getName()));
            }
        }
        if (lineage.ancestry.isEmpty()) {
            lineage.ancestry.put(species, 1.0f);
        }
        lineage.motherId = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
        lineage.fatherId = tag.hasUUID("Father") ? tag.getUUID("Father") : null;
        lineage.generation = tag.getInt("Generation");
        return lineage;
    }
}

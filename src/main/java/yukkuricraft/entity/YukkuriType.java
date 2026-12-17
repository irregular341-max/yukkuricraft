package yukkuricraft.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.registry.ModItems;
import yukkuricraft.lineage.Baseline;
import yukkuricraft.lineage.LineageStat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

// Every species of Yukkuri (and subspecies): the one place for what is true of a whole kind. To add one: add a line
// here, then add its hair (and accessory) files.
//   Hair model:    geo/entity/<name>_hair.geo.json      texture: textures/entity/<name>_hair.png
//   Accessory:     geo/entity/<item id>.geo.json        texture: textures/entity/<item id>.png
//   Drops:         what it leaves behind when it dies (see Drop). Not every type drops bean paste: use List.of()
//                  for none, or list whatever food (or anything) the type should give.
//   Baseline:      (optional) the inherited stats it starts from where they differ from the default, see Baseline
//                  and LineageStats. Wild ones of this species are born near these, and their descendants drift.
//   Parent:        (optional) a subspecies names the species it comes from and starts from that species' baseline,
//                  overriding only what differs. Example:
//        MARISA_NORTHERN("marisa_northern", MARISA, () -> ModItems.ZEHAT, List.of(...),
//                new Baseline().set(LineageStats.TRUST, 0.8f)),
// Hybrids (a pair of species whose children can be a third kind) are registered with registerHybrid.
public enum YukkuriType {
    MARISA("marisa", () -> ModItems.ZEHAT, List.of(new Drop(() -> ModItems.BEAN_PASTE, 1, 2, 1.0f))),
    REIMU("reimu", () -> ModItems.REIMU_BOW, List.of(new Drop(() -> ModItems.BEAN_PASTE, 1, 2, 1.0f)));

    // One thing a type can drop: between min and max of the item, each death having this chance (0 to 1) of it
    public record Drop(Supplier<Item> item, int min, int max, float chance) {
    }

    private final String name;
    private final Supplier<Item> accessory; // Supplier so items can be registered after this loads
    private final List<Drop> drops;
    @Nullable
    private final YukkuriType parent;  // the species this is a subspecies of
    private final Baseline baseline;

    YukkuriType(String name, Supplier<Item> accessory, List<Drop> drops) {
        this(name, null, accessory, drops, new Baseline());
    }

    YukkuriType(String name, @Nullable YukkuriType parent, Supplier<Item> accessory, List<Drop> drops,
                Baseline baseline) {
        this.name = name;
        this.parent = parent;
        this.accessory = accessory;
        this.drops = drops;
        this.baseline = baseline;
    }

    // The value of an inherited stat a wild one of this kind starts from: its own, else its parent species', else the
    // stat's default
    public float baseline(LineageStat stat) {
        Float own = this.baseline.get(stat);
        if (own != null) {
            return own;
        }
        return this.parent != null ? this.parent.baseline(stat) : stat.defaultValue();
    }

    // The species this is a subspecies of, if any
    @Nullable
    public YukkuriType parent() {
        return this.parent;
    }

    // The base species: itself, or the species it is a subspecies of (all the way up)
    public YukkuriType species() {
        return this.parent == null ? this : this.parent.species();
    }

    // ---- Hybrids ----

    // A pair of kinds whose children can be a third kind: a chance of the hybrid, otherwise one parent's kind as usual
    private record Pair(YukkuriType first, YukkuriType second) {
        static Pair of(YukkuriType a, YukkuriType b) {
            return a.ordinal() <= b.ordinal() ? new Pair(a, b) : new Pair(b, a);
        }
    }

    private record Hybrid(YukkuriType result, float chance) {
    }

    private static final Map<Pair, Hybrid> HYBRIDS = new HashMap<>();

    // Called once at startup, for example registerHybrid(ALICE, PATCHOULI, ALICE_PATCHOULI, 0.25f)
    public static void registerHybrid(YukkuriType a, YukkuriType b, YukkuriType result, float chance) {
        HYBRIDS.put(Pair.of(a, b), new Hybrid(result, chance));
    }

    // The kind a baby of these two parents is: the hybrid of the pair if they have one and the roll allows it,
    // otherwise one parent's kind or the other's
    public static YukkuriType offspring(YukkuriType a, YukkuriType b, RandomSource random) {
        if (a == b) {
            return a;
        }
        Hybrid hybrid = HYBRIDS.get(Pair.of(a, b));
        if (hybrid != null && random.nextFloat() < hybrid.chance()) {
            return hybrid.result();
        }
        return random.nextBoolean() ? a : b;
    }

    // Rolls this type's drops for one death
    public List<ItemStack> rollDrops(RandomSource random) {
        List<ItemStack> result = new ArrayList<>();
        for (Drop drop : this.drops) {
            if (random.nextFloat() < drop.chance()) {
                int count = drop.min() + random.nextInt(Math.max(0, drop.max() - drop.min()) + 1);
                if (count > 0) {
                    result.add(new ItemStack(drop.item().get(), count));
                }
            }
        }
        return result;
    }

    public String getName() {
        return name;
    }

    @Nullable
    public Item getAccessory() {
        return accessory.get();
    }

    public static YukkuriType byId(int id) {
        YukkuriType[] all = values();
        return id >= 0 && id < all.length ? all[id] : MARISA;
    }

    public static YukkuriType byName(String name) {
        for (YukkuriType type : values()) {
            if (type.name.equals(name)) return type;
        }
        return MARISA;
    }

    public static YukkuriType random(RandomSource random) {
        YukkuriType[] all = values();
        return all[random.nextInt(all.length)];
    }
}

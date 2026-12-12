package yukkuricraft.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.item.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

// Every kind of Yukkuri. To add one: add a line here, then add its hair (and accessory) files.
//   Hair model:    geo/entity/<name>_hair.geo.json      texture: textures/entity/<name>_hair.png
//   Accessory:     geo/entity/<item id>.geo.json        texture: textures/entity/<item id>.png
//   Drops:         the last argument is what it leaves behind when it dies (see Drop). Not every type drops
//                  bean paste: use List.of() for none, or list whatever food (or anything) the type should give.
public enum YukkuriType {
    MARISA("marisa", () -> ModItems.ZEHAT, List.of(new Drop(() -> ModItems.BEAN_PASTE, 1, 2, 1.0f))),
    REIMU("reimu", () -> ModItems.REIMU_BOW, List.of(new Drop(() -> ModItems.BEAN_PASTE, 1, 2, 1.0f)));

    // One thing a type can drop: between min and max of the item, each death having this chance (0 to 1) of it
    public record Drop(Supplier<Item> item, int min, int max, float chance) {
    }

    private final String name;
    private final Supplier<Item> accessory; // Supplier so items can be registered after this loads
    private final List<Drop> drops;

    YukkuriType(String name, Supplier<Item> accessory, List<Drop> drops) {
        this.name = name;
        this.accessory = accessory;
        this.drops = drops;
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

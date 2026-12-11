package yukkuricraft.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.item.ModItems;

import java.util.function.Supplier;

// Every kind of Yukkuri. To add one: add a line here, then add its hair (and accessory) files.
//   Hair model:    geo/entity/<name>_hair.geo.json      texture: textures/entity/<name>_hair.png
//   Accessory:     geo/entity/<item id>.geo.json        texture: textures/entity/<item id>.png
public enum YukkuriType {
    MARISA("marisa", () -> ModItems.ZEHAT),
    REIMU("reimu", () -> ModItems.REIMU_BOW);

    private final String name;
    private final Supplier<Item> accessory; // Supplier so items can be registered after this loads

    YukkuriType(String name, Supplier<Item> accessory) {
        this.name = name;
        this.accessory = accessory;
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

package yukkuricraft.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.block.ModBlocks;
import yukkuricraft.entity.ModEntities;

public class ModItems {
    public static final Item YUKKURI_SPAWN_EGG = register("yukkuri_spawn_egg",
            new SpawnEggItem(ModEntities.YUKKURI, 0xF5E6C8, 0xC8102E, new Item.Properties()));

    // durability() also limits the stack size to 1
    public static final Item ZEHAT = register("zehat",
            new Item(new Item.Properties().durability(32)));

    public static final Item REIMU_BOW = register("reimu_bow",
            new Item(new Item.Properties().stacksTo(1)));

    // Made from Reimu's Bow and a stick. Right-click a Yukkuri to see its details and paths.
    public static final Item GOHEI = register("gohei",
            new GoheiItem(new Item.Properties().stacksTo(1)));

    public static final Item YUKKURI_NEST = register("yukkuri_nest",
            new BlockItem(ModBlocks.YUKKURI_NEST, new Item.Properties()));

    // Yukkuri make this from grass they pick, to feed the little ones. A player can eat it or craft it too.
    public static final Item GRASS_DANGO = register("grass_dango",
            new Item(new Item.Properties().food(
                    new FoodProperties.Builder().nutrition(3).saturationModifier(0.4f).build())));

    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, name), item);
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(YUKKURI_NEST));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS)
                .register(entries -> entries.accept(GRASS_DANGO));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS)
                .register(entries -> entries.accept(YUKKURI_SPAWN_EGG));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> {
                    entries.accept(ZEHAT);
                    entries.accept(REIMU_BOW);
                    entries.accept(GOHEI);
                });
    }
}

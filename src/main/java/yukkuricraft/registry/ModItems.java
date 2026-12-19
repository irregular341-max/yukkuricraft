package yukkuricraft.registry;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.gohei.GoheiItem;
import yukkuricraft.item.SummoningDoughItem;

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

    // Right-click to bring six Yukkuri into the world somewhere nearby. Used up. Players start with one; craftable too.
    public static final Item SUSPICIOUS_DOUGH = register("suspicious_dough",
            new SummoningDoughItem(new Item.Properties()));

    public static final Item YUKKURI_NEST = register("yukkuri_nest",
            new BlockItem(ModBlocks.YUKKURI_NEST, new Item.Properties()));

    // Yukkuri make this from grass they pick, to feed the little ones. A player can eat it or craft it too.
    public static final Item GRASS_DANGO = register("grass_dango",
            new Item(new Item.Properties().food(
                    new FoodProperties.Builder().nutrition(3).saturationModifier(0.4f).build())));

    // What a Yukkuri gets from breaking grass: soft grass is sweet, hard grass bitter (see food/GrassQuality). Only
    // Yukkuri get these: a player breaking grass gets the usual drops. They have no food properties because only a
    // Yukkuri eats them (see YukkuriFoods).
    public static final Item SOFT_GRASS = register("soft_grass", new Item(new Item.Properties()));
    public static final Item FIRM_GRASS = register("firm_grass", new Item(new Item.Properties()));
    public static final Item HARD_GRASS = register("hard_grass", new Item(new Item.Properties()));

    // What Reimu and Marisa Yukkuri are filled with: they drop it when they die. See YukkuriType for who drops what.
    public static final Item BEAN_PASTE = register("bean_paste",
            new Item(new Item.Properties().food(
                    new FoodProperties.Builder().nutrition(4).saturationModifier(0.3f).build())));

    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, name), item);
    }

    private static final String STARTER_TAG = "yukkuricraft_starter_dough"; // saved with the player
    private static final int STARTER_DOUGH = 1; // each one brings six Yukkuri

    // Every player gets some dough the first time they join a world
    private static void giveStarterDough(ServerPlayer player) {
        if (player.getTags().contains(STARTER_TAG)) {
            return;
        }
        player.addTag(STARTER_TAG);
        player.getInventory().placeItemBackInInventory(new ItemStack(SUSPICIOUS_DOUGH, STARTER_DOUGH));
    }

    public static void register() {
        GoheiItem.registerEvents();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> giveStarterDough(handler.getPlayer()));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(YUKKURI_NEST));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS)
                .register(entries -> {
                    entries.accept(GRASS_DANGO);
                    entries.accept(SOFT_GRASS);
                    entries.accept(FIRM_GRASS);
                    entries.accept(HARD_GRASS);
                    entries.accept(BEAN_PASTE);
                });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS)
                .register(entries -> entries.accept(YUKKURI_SPAWN_EGG));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> {
                    entries.accept(ZEHAT);
                    entries.accept(REIMU_BOW);
                    entries.accept(GOHEI);
                    entries.accept(SUSPICIOUS_DOUGH);
                });
    }
}

package yukkuricraft.registry;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import yukkuricraft.Yukkuricraft;

// The Yukkuricraft tab in the creative inventory: every item in the mod in one place.
// To add a new item, add one more output.accept(...) line below.
public class ModCreativeTabs {
    @SuppressWarnings("unused") // registering it is what matters
    public static final CreativeModeTab MAIN = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "main"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.yukkuricraft.main"))
                    .icon(() -> new ItemStack(ModItems.ZEHAT))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.YUKKURI_SPAWN_EGG);
                        output.accept(ModItems.SUSPICIOUS_DOUGH);
                        output.accept(ModItems.YUKKURI_NEST);
                        output.accept(ModItems.ZEHAT);
                        output.accept(ModItems.REIMU_BOW);
                        output.accept(ModItems.GOHEI);
                        output.accept(ModItems.GRASS_DANGO);
                        output.accept(ModItems.SOFT_GRASS);
                        output.accept(ModItems.FIRM_GRASS);
                        output.accept(ModItems.HARD_GRASS);
                        output.accept(ModItems.BEAN_PASTE);
                    })
                    .build());

    // Calling this makes sure the class (and so the tab above) loads at startup
    public static void register() {
    }
}

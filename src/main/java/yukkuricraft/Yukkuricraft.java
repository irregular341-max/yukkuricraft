package yukkuricraft;

import net.fabricmc.api.ModInitializer;
import yukkuricraft.block.ModBlocks;
import yukkuricraft.entity.ModEntities;
import yukkuricraft.item.ModCreativeTabs;
import yukkuricraft.item.ModItems;

public class Yukkuricraft implements ModInitializer {
    public static final String MOD_ID = "yukkuricraft";

    @Override
    public void onInitialize() {
        ModSounds.register();
        ModBlocks.register();
        ModEntities.register();
        ModItems.register();
        ModCreativeTabs.register(); // after the items: the tab lists them
    }
}

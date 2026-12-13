package yukkuricraft;

import net.fabricmc.api.ModInitializer;
import yukkuricraft.block.ModBlocks;
import yukkuricraft.entity.ModEntities;
import yukkuricraft.entity.NestUpkeep;
import yukkuricraft.item.ModCreativeTabs;
import yukkuricraft.item.ModItems;
import yukkuricraft.network.GoheiActionPayload;
import yukkuricraft.network.GoheiReportPayload;

public class Yukkuricraft implements ModInitializer {
    public static final String MOD_ID = "yukkuricraft";

    @Override
    public void onInitialize() {
        GoheiReportPayload.register();
        GoheiActionPayload.register();
        ModSounds.register();
        ModBlocks.register();
        NestUpkeep.register();
        ModEntities.register();
        ModItems.register();
        ModCreativeTabs.register(); // after the items: the tab lists them
    }
}

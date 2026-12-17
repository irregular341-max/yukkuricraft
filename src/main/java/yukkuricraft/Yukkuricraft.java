package yukkuricraft;

import net.fabricmc.api.ModInitializer;
import yukkuricraft.registry.ModBlocks;
import yukkuricraft.registry.ModEntities;
import yukkuricraft.nest.NestUpkeep;
import yukkuricraft.registry.ModCreativeTabs;
import yukkuricraft.registry.ModItems;
import yukkuricraft.network.GoheiActionPayload;
import yukkuricraft.network.GoheiReportPayload;
import yukkuricraft.registry.ModSounds;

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

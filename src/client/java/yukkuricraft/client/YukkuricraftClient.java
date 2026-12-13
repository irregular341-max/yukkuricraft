package yukkuricraft;

import yukkuricraft.client.ClientFollow;
import yukkuricraft.client.GoheiReportScreen;
import yukkuricraft.client.LocateMarkers;
import yukkuricraft.client.YukkuriRenderer;
import yukkuricraft.entity.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import yukkuricraft.network.GoheiReportPayload;

public class YukkuricraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.YUKKURI, YukkuriRenderer::new);
        // The gohei's report opens as a window (the packet is handled on the game's main thread)
        ClientPlayNetworking.registerGlobalReceiver(GoheiReportPayload.TYPE, (payload, context) ->
                context.client().setScreen(new GoheiReportScreen(payload.report())));
        LocateMarkers.register();
        ClientFollow.register();
    }
}

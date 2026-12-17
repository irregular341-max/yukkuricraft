package yukkuricraft.client;

import yukkuricraft.client.gohei.ClientFollow;
import yukkuricraft.client.gohei.GoheiReportScreen;
import yukkuricraft.client.gohei.LocateMarkers;
import yukkuricraft.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import yukkuricraft.network.GoheiReportPayload;

public class YukkuricraftClient implements ClientModInitializer {
    @Override
    @SuppressWarnings("resource") // Minecraft needs no closing
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.YUKKURI, YukkuriRenderer::new);
        // The gohei's report opens as a window (the packet is handled on the game's main thread)
        ClientPlayNetworking.registerGlobalReceiver(GoheiReportPayload.TYPE, (payload, context) ->
                context.client().setScreen(new GoheiReportScreen(payload.report())));
        LocateMarkers.register();
        ClientFollow.register();
    }
}

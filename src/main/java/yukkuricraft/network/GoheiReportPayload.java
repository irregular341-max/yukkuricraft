package yukkuricraft.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import yukkuricraft.Yukkuricraft;

// The gohei's report, sent to the player's game to show in a window instead of the chat
public record GoheiReportPayload(GoheiReport report) implements CustomPacketPayload {
    public static final Type<GoheiReportPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "gohei_report"));
    public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, GoheiReportPayload> CODEC =
            GoheiReport.CODEC.map(GoheiReportPayload::new, GoheiReportPayload::report);

    public static void register() {
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
    }

    public static void send(ServerPlayer player, GoheiReport report) {
        ServerPlayNetworking.send(player, new GoheiReportPayload(report));
    }

    @Override
    @SuppressWarnings("NullableProblems") // vanilla annotates its overrides
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

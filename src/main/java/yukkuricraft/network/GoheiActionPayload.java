package yukkuricraft.network;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.gohei.GoheiButtons;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.gohei.GoheiItem;

// A button pressed in the gohei's window (see GoheiButtons): sent to the server, which does it and sends the report
// again
public record GoheiActionPayload(String button, int entityId) implements CustomPacketPayload {
    private static final int MAX_ID_LENGTH = 64;
    private static final double MAX_DISTANCE_SQR = 64.0 * 64.0;

    public static final Type<GoheiActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "gohei_action"));
    public static final StreamCodec<ByteBuf, GoheiActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_ID_LENGTH), GoheiActionPayload::button,
            ByteBufCodecs.VAR_INT, GoheiActionPayload::entityId,
            GoheiActionPayload::new);

    public static void register() {
        PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> payload.handle(context.player()));
    }

    // Only while the player holds a gohei and the Yukkuri is close enough to have been clicked
    @SuppressWarnings("resource") // ServerLevel needs no closing
    private void handle(ServerPlayer player) {
        Entity entity = player.serverLevel().getEntity(entityId);
        if (!(entity instanceof YukkuriEntity yukkuri) || GoheiItem.modeOf(player) == null
                || player.distanceToSqr(yukkuri) > MAX_DISTANCE_SQR) {
            return;
        }
        if (GoheiButtons.press(button, player, yukkuri)) {
            yukkuri.sendReport(player);
        }
    }

    @Override
    @SuppressWarnings("NullableProblems") // vanilla annotates its overrides
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

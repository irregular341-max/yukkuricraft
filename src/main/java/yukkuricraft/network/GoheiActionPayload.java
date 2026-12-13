package yukkuricraft.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import io.netty.buffer.ByteBuf;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.item.GoheiItem;

// A button pressed in the gohei's window: sent to the server, which does it and sends the report again
public record GoheiActionPayload(int action, int entityId) implements CustomPacketPayload {
    public static final int TOGGLE_PATHS = 0;
    public static final int CYCLE_MODE = 1;
    private static final double MAX_DISTANCE_SQR = 64.0 * 64.0;

    public static final Type<GoheiActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "gohei_action"));
    public static final StreamCodec<ByteBuf, GoheiActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GoheiActionPayload::action,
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
        switch (action) {
            case TOGGLE_PATHS -> yukkuri.togglePaths(player);
            case CYCLE_MODE -> GoheiItem.cycleMode(player);
            default -> {
                return;
            }
        }
        yukkuri.sendReport(player);
    }

    @Override
    @SuppressWarnings("NullableProblems") // vanilla annotates its overrides
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

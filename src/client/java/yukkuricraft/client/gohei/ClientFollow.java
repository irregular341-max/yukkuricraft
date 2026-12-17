package yukkuricraft.client.gohei;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

// "Follow" in the gohei's window: the camera looks out from the Yukkuri until the player sneaks, it dies or goes
// out of range. Only the view changes; it is the player's own game.
public final class ClientFollow {
    private static final String HINT = "Following a Yukkuri: sneak to stop";
    private static int followedId = -1;

    private ClientFollow() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientFollow::tick);
    }

    public static void start(int entityId) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        Entity entity = client.level.getEntity(entityId);
        if (entity == null) {
            client.gui.setOverlayMessage(Component.literal("That Yukkuri is too far away to follow"), false);
            return;
        }
        followedId = entityId;
        client.setCameraEntity(entity);
        client.gui.setOverlayMessage(Component.literal(HINT), false);
    }

    private static void tick(Minecraft client) {
        if (followedId < 0) {
            return;
        }
        Entity entity = client.level == null ? null : client.level.getEntity(followedId);
        if (entity == null || !entity.isAlive() || client.player == null || client.options.keyShift.isDown()) {
            stop(client);
        } else if (client.player.tickCount % 40 == 0) {
            client.gui.setOverlayMessage(Component.literal(HINT), false);
        }
    }

    private static void stop(Minecraft client) {
        followedId = -1;
        if (client.player != null) {
            client.setCameraEntity(client.player);
        }
    }
}

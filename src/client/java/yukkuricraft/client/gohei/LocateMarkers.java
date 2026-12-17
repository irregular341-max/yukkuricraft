package yukkuricraft.client.gohei;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

// "Locate" in the gohei's window: a column of light over the place for a while, a trail of sparkles pointing the way
// when it is far off, and a line above the hotbar with how far and which way. Done on the player's own game.
public final class LocateMarkers {
    private static final int LIFETIME = 20 * 45;       // how long a marker lasts
    private static final int MAX_MARKERS = 4;
    private static final int COLUMN_HEIGHT = 40;
    private static final double COLUMN_RANGE = 48.0;   // columns are only drawn this close (particles aren't shown further)
    private static final double ARRIVED = 3.0;
    private static final String[] COMPASS = {"east", "south-east", "south", "south-west", "west", "north-west", "north",
            "north-east"};

    private record Marker(BlockPos pos, String label, long expires) {
    }

    private static final List<Marker> markers = new ArrayList<>();

    private LocateMarkers() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(LocateMarkers::tick);
    }

    public static void add(BlockPos pos, String label) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        markers.removeIf(marker -> marker.pos.equals(pos));
        markers.add(new Marker(pos, label, client.level.getGameTime() + LIFETIME));
        while (markers.size() > MAX_MARKERS) {
            markers.removeFirst();
        }
        showDistance(client, markers.getLast());
    }

    private static void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            markers.clear();
            return;
        }
        if (markers.isEmpty()) {
            return;
        }
        long now = client.level.getGameTime();
        Vec3 player = client.player.position();
        markers.removeIf(marker -> {
            boolean arrived = Math.abs(player.x - (marker.pos.getX() + 0.5)) < ARRIVED
                    && Math.abs(player.z - (marker.pos.getZ() + 0.5)) < ARRIVED
                    && Math.abs(player.y - marker.pos.getY()) < ARRIVED + 2;
            if (arrived) {
                client.gui.setOverlayMessage(Component.literal(marker.label + ": you're here"), false);
            }
            return arrived || now > marker.expires;
        });
        for (Marker marker : markers) {
            double dx = marker.pos.getX() + 0.5 - player.x;
            double dz = marker.pos.getZ() + 0.5 - player.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal < COLUMN_RANGE && now % 3 == 0) {
                for (int up = 0; up < COLUMN_HEIGHT; up += 2) {
                    client.level.addParticle(ParticleTypes.END_ROD, marker.pos.getX() + 0.5,
                            marker.pos.getY() + up + 0.2, marker.pos.getZ() + 0.5, 0.0, 0.0, 0.0);
                }
            }
            if (horizontal > 12.0 && now % 8 == 0) { // a short trail of sparkles in front of the player, toward it
                for (int step = 3; step <= 8; step++) {
                    client.level.addParticle(ParticleTypes.END_ROD, player.x + dx / horizontal * step,
                            player.y + 1.3, player.z + dz / horizontal * step, 0.0, 0.0, 0.0);
                }
            }
        }
        if (now % 20 == 0 && !markers.isEmpty()) {
            showDistance(client, markers.getLast());
        }
    }

    private static void showDistance(Minecraft client, Marker marker) {
        if (client.player == null) {
            return;
        }
        double dx = marker.pos.getX() + 0.5 - client.player.getX();
        double dz = marker.pos.getZ() + 0.5 - client.player.getZ();
        int dy = marker.pos.getY() - client.player.getBlockY();
        int index = Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4.0)), 8); // 0 = east, +z is south
        String height = Math.abs(dy) < 3 ? "" : dy > 0 ? ", " + dy + " up" : ", " + -dy + " down";
        client.gui.setOverlayMessage(Component.literal(marker.label + ": " + Math.round(Math.sqrt(dx * dx + dz * dz))
                + " blocks " + COMPASS[index] + height), false);
    }
}

package yukkuricraft.item;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import yukkuricraft.entity.EasyPlace;
import yukkuricraft.entity.NestStash;
import yukkuricraft.entity.YukkuriEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// The gohei's area scan (right-click the ground): lists the nests within about 32 blocks in the chat, and for a
// few seconds outlines each easy place on the floor in orange, with a white beam over the nest block and green
// sparkles at the openings. Only the player who scanned sees it.
@SuppressWarnings("resource") // Level needs no closing
public final class NestScan {
    private static final int RADIUS = 32;
    private static final int SHOW_TICKS = 200;     // the outline stays for ten seconds
    private static final int REDRAW_TICKS = 5;
    private static final int MAX_LISTED = 8;       // nests listed in the chat (the nearest ones)
    private static final int MAX_POINTS = 800;     // particles per redraw
    private static final DustParticleOptions OUTLINE = new DustParticleOptions(new Vector3f(1.0f, 0.55f, 0.1f), 1.2f);

    private record Display(ResourceKey<Level> dimension, List<Vec3> outline, List<Vec3> beams, List<Vec3> openings,
                           long endsAt) {
    }

    private static final Map<UUID, Display> DISPLAYS = new HashMap<>();

    private NestScan() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(NestScan::tick);
    }

    public static void start(ServerPlayer player, ServerLevel level) {
        // Every nest anyone lives at, was born at, or has food stashed in
        Set<BlockPos> found = new HashSet<>();
        for (YukkuriEntity yukkuri : level.getEntitiesOfClass(YukkuriEntity.class,
                player.getBoundingBox().inflate(RADIUS), LivingEntity::isAlive)) {
            if (yukkuri.getNestPos() != null) {
                found.add(yukkuri.getNestPos());
            }
            if (yukkuri.getNatalNestPos() != null) {
                found.add(yukkuri.getNatalNestPos());
            }
        }
        found.addAll(NestStash.get(level).positions());

        List<BlockPos> nests = new ArrayList<>();
        for (BlockPos nest : found) {
            if (nest.distSqr(player.blockPosition()) <= (double) RADIUS * RADIUS) {
                nests.add(nest);
            }
        }
        nests.sort(Comparator.comparingDouble(nest -> nest.distSqr(player.blockPosition())));

        if (nests.isEmpty()) {
            player.sendSystemMessage(Component.literal("No nests within " + RADIUS + " blocks."));
            DISPLAYS.remove(player.getUUID());
            return;
        }

        player.sendSystemMessage(Component.literal("--- " + nests.size() + " nest(s) within " + RADIUS + " blocks ---"));
        List<Vec3> outline = new ArrayList<>();
        List<Vec3> beams = new ArrayList<>();
        List<Vec3> openings = new ArrayList<>();
        for (int i = 0; i < nests.size(); i++) {
            BlockPos nest = nests.get(i);
            EasyPlace place = EasyPlace.find(level, nest);
            if (i < MAX_LISTED) {
                player.sendSystemMessage(Component.literal(nest.getX() + " " + nest.getY() + " " + nest.getZ() + " ("
                        + Math.round(Math.sqrt(nest.distSqr(player.blockPosition()))) + " blocks): "
                        + YukkuriEntity.describeFamily(level, nest) + ", litters "
                        + YukkuriEntity.countLitters(level, nest) + "/" + YukkuriEntity.MAX_LITTERS
                        + ", " + place.describe() + ", quality " + place.score()
                        + ", stash " + YukkuriEntity.countStash(level, nest)));
            }
            addOutline(place, outline);
            for (int h = 0; h < 6; h++) {
                beams.add(Vec3.atCenterOf(nest).add(0, 0.4 * h, 0));
            }
            for (BlockPos exit : place.exits()) {
                openings.add(Vec3.atCenterOf(exit));
            }
        }
        if (nests.size() > MAX_LISTED) {
            player.sendSystemMessage(Component.literal("...and " + (nests.size() - MAX_LISTED) + " farther away"));
        }
        DISPLAYS.put(player.getUUID(), new Display(level.dimension(), outline, beams, openings,
                level.getServer().getTickCount() + SHOW_TICKS));
    }

    // Dots along the floor edge of every side of the room that has no room cell next to it
    private static void addOutline(EasyPlace place, List<Vec3> out) {
        Set<BlockPos> inside = new HashSet<>(place.cells());
        for (BlockPos cell : place.cells()) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (inside.contains(cell.relative(dir))) {
                    continue;
                }
                Direction along = dir.getClockWise();
                Vec3 edge = Vec3.atBottomCenterOf(cell).add(dir.getStepX() * 0.5, 0.1, dir.getStepZ() * 0.5);
                for (int step = -2; step <= 2; step++) {
                    out.add(edge.add(along.getStepX() * 0.22 * step, 0, along.getStepZ() * 0.22 * step));
                }
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (DISPLAYS.isEmpty() || server.getTickCount() % REDRAW_TICKS != 0) {
            return;
        }
        Iterator<Map.Entry<UUID, Display>> it = DISPLAYS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Display> entry = it.next();
            Display display = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || server.getTickCount() >= display.endsAt()) {
                it.remove();
                continue;
            }
            if (!player.level().dimension().equals(display.dimension())) {
                continue;
            }
            ServerLevel level = (ServerLevel) player.level();
            int budget = MAX_POINTS;
            for (Vec3 at : display.outline()) {
                if (budget-- <= 0) {
                    break;
                }
                level.sendParticles(player, OUTLINE, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            for (Vec3 at : display.beams()) {
                level.sendParticles(player, ParticleTypes.END_ROD, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            for (Vec3 at : display.openings()) {
                level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0);
            }
        }
    }
}

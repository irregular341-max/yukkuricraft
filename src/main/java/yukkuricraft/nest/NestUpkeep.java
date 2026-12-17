package yukkuricraft.nest;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import yukkuricraft.registry.ModBlocks;
import yukkuricraft.entity.YukkuriEntity;

// Nests nobody lives in don't last. Every Yukkuri (adult, adolescent or baby) reports its home nest now and then;
// every few seconds this checks the nests it has heard of. A nest that has had no one living there for a whole
// in-game day (counted only while that part of the world is loaded and running) is given up:
//  - whatever food is stashed in it falls out as items, and
//  - if it is a Yukkuri Nest block it disappears. A carpet or any other block someone placed is left alone;
//    it just stops being tracked, and a Yukkuri can move in again later.
public final class NestUpkeep {
    private static final int SWEEP_TICKS = 200;
    public static final int ABANDON_AFTER_TICKS = 24000;

    private NestUpkeep() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(NestUpkeep::sweep);
    }

    private static void sweep(ServerLevel level) {
        if (level.getGameTime() % SWEEP_TICKS != 0) {
            return;
        }
        NestStash stash = NestStash.get(level);
        for (BlockPos nest : stash.trackedNests()) {
            if (!level.isPositionEntityTicking(nest)) {
                continue; // nobody is around to live there, so no time passes for it
            }
            if (stash.addIdle(nest, SWEEP_TICKS) < ABANDON_AFTER_TICKS) {
                continue;
            }
            if (YukkuriEntity.isInhabited(level, nest)) {
                stash.resetIdle(nest); // someone is home after all
                continue;
            }
            stash.spill(level, nest);
            stash.untrack(nest);
            if (level.getBlockState(nest).is(ModBlocks.YUKKURI_NEST)) {
                level.destroyBlock(nest, false);
            }
        }
    }
}

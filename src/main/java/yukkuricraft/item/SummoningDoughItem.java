package yukkuricraft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.ModEntities;

// How Yukkuri come into the world (besides the spawn egg). Right-click: six Yukkuri, each of a random type and eye
// set, appear together somewhere suitable not far from the player, everybody is told, and the dough is used up.
// New players start with one (see ModItems.giveStarterDough); it can also be crafted.
@SuppressWarnings({"resource", "NullableProblems"}) // Level needs no closing; vanilla annotates its overrides
public class SummoningDoughItem extends Item {
    private static final int GROUP_SIZE = 6;
    private static final int MIN_DISTANCE = 16;   // how far from the player the group appears
    private static final int MAX_DISTANCE = 48;
    private static final int SITE_ATTEMPTS = 60;  // random places tried before giving up
    private static final int SCATTER = 3;         // the group spreads over this many blocks around the site

    public SummoningDoughItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }

        BlockPos site = findSite(serverLevel, player.blockPosition());
        if (site == null) {
            player.displayClientMessage(Component.translatable("message.yukkuricraft.no_site"), true);
            return InteractionResultHolder.fail(stack);
        }

        RandomSource random = serverLevel.getRandom();
        int spawned = 0;
        for (int i = 0; i < GROUP_SIZE; i++) {
            BlockPos at = i == 0 ? site : scatter(serverLevel, site, random);
            // Each one rolls its own type and eyes in YukkuriEntity.finalizeSpawn
            if (ModEntities.YUKKURI.spawn(serverLevel, at, MobSpawnType.MOB_SUMMONED) != null) {
                spawned++;
            }
        }
        if (spawned == 0) {
            return InteractionResultHolder.fail(stack);
        }

        serverLevel.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("message.yukkuricraft.summoned").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                false);
        serverLevel.playSound(null, site, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0f, 1.5f);
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, site.getX() + 0.5, site.getY() + 0.5, site.getZ() + 0.5,
                60, 1.5, 0.5, 1.5, 0.02);

        // Say where, since it can be out of sight
        int dx = site.getX() - player.getBlockX();
        int dz = site.getZ() - player.getBlockZ();
        player.sendSystemMessage(Component.translatable("message.yukkuricraft.summoned_where",
                (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz)),
                Direction.getNearest(dx, 0, dz).getName()));

        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    // A random suitable place 16 to 48 blocks from the player, or null if none turns up
    @Nullable
    private static BlockPos findSite(ServerLevel level, BlockPos around) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < SITE_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            BlockPos column = new BlockPos(around.getX() + (int) Math.round(Math.cos(angle) * distance), 0,
                    around.getZ() + (int) Math.round(Math.sin(angle) * distance));
            BlockPos standing = standingSpot(level, column);
            if (standing != null) {
                return standing;
            }
        }
        return null;
    }

    // A spot near the site for one more Yukkuri; the site itself if nothing else works
    private static BlockPos scatter(ServerLevel level, BlockPos site, RandomSource random) {
        for (int attempt = 0; attempt < 10; attempt++) {
            BlockPos column = new BlockPos(site.getX() + random.nextInt(SCATTER * 2 + 1) - SCATTER, 0,
                    site.getZ() + random.nextInt(SCATTER * 2 + 1) - SCATTER);
            BlockPos standing = standingSpot(level, column);
            if (standing != null && Math.abs(standing.getY() - site.getY()) <= 2) {
                return standing;
            }
        }
        return site;
    }

    // Where a Yukkuri could stand in this column: on the surface, on grass, dirt or similar, with two air blocks
    // above it and no water. Null if the chunk isn't loaded or the ground isn't suitable.
    @Nullable
    private static BlockPos standingSpot(ServerLevel level, BlockPos column) {
        if (!level.isLoaded(column)) {
            return null;
        }
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        BlockPos ground = pos.below();
        boolean ok = level.getBlockState(ground).is(BlockTags.DIRT)
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir()
                && level.getFluidState(pos).isEmpty()
                && level.getFluidState(ground).isEmpty();
        return ok ? pos : null;
    }
}

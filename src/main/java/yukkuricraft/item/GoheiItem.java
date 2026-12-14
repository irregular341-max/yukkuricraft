package yukkuricraft.item;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.block.ModBlocks;
import yukkuricraft.entity.NestContainer;
import yukkuricraft.entity.NestStash;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.network.GoheiReportPayload;


// A shrine wand.
//  - Right-click a Yukkuri: open a window of what it knows (nest, hunger, pregnancy, breeding...) and turn on or off a trail
//    of particles showing its paths while you hold the gohei. See YukkuriEntity.inspect. Sneak + right-click a
//    Yukkuri: just the particles, no window.
//  - Left-click a Yukkuri: it forgets everything it has learned about the world (and isn't hurt).
//  - Right-click a nest (the nest block, or a carpet a Yukkuri lives on): open it like a chest (nine slots) to see
//    and change its food stash. Sneak + right-click instead explains how good its easy place is, face by face.
//  - Right-click any other block: scan for nests within about 32 blocks (see NestScan).
//  - Sneak + right-click in the air: change what the path particles show (see TraceMode).
@SuppressWarnings({"resource", "NullableProblems"}) // Level needs no closing; vanilla annotates its overrides
public class GoheiItem extends Item {
    private static final String MODE_KEY = "TraceMode";

    public GoheiItem(Properties properties) {
        super(properties);
    }

    // Called once at startup
    public static void registerEvents() {
        NestScan.register();
        YukkuriEntity.registerGoheiSections();
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player.isSpectator() || !player.getItemInHand(hand).is(ModItems.GOHEI)
                    || !(entity instanceof YukkuriEntity yukkuri)) {
                return InteractionResult.PASS;
            }
            if (!world.isClientSide()) {
                yukkuri.forgetMemory(player);
            }
            return InteractionResult.SUCCESS; // not an attack
        });
    }

    // What this gohei's path display shows (kept on the item)
    public static TraceMode modeOf(ItemStack stack) {
        return TraceMode.byOrdinal(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getInt(MODE_KEY));
    }

    // What this player's gohei shows, or null if they aren't holding one
    @Nullable
    public static TraceMode modeOf(Player player) {
        if (player.getMainHandItem().is(ModItems.GOHEI)) {
            return modeOf(player.getMainHandItem());
        }
        return player.getOffhandItem().is(ModItems.GOHEI) ? modeOf(player.getOffhandItem()) : null;
    }

    // Changes what the path particles show (from sneak + right-click in the air, or the window's Mode button)
    public static void cycleMode(Player player, ItemStack stack) {
        TraceMode next = modeOf(stack).next();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(MODE_KEY, next.ordinal()));
        player.displayClientMessage(Component.literal("Gohei shows " + next.getLabel()), true);
    }

    public static void cycleMode(Player player) {
        cycleMode(player, player.getMainHandItem().is(ModItems.GOHEI) ? player.getMainHandItem() : player.getOffhandItem());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide()) {
            cycleMode(player, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (!(target instanceof YukkuriEntity yukkuri)) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            if (player.isShiftKeyDown()) {
                yukkuri.togglePaths(player); // just the particles, no window
            } else {
                yukkuri.inspect(player);
            }
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level instanceof ServerLevel serverLevel) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        if (!YukkuriEntity.isNestBlock(level.getBlockState(pos))) {
            NestScan.start(player, serverLevel);
        } else if (player.isShiftKeyDown()) {
            explainNest(player, serverLevel, pos);
        } else {
            boolean isNest = level.getBlockState(pos).is(ModBlocks.YUKKURI_NEST)
                    || !YukkuriEntity.getNestOccupants(level, pos).isEmpty()
                    || NestStash.get(serverLevel).hasAny(pos);
            if (!isNest) {
                player.displayClientMessage(Component.literal("No Yukkuri lives here."), true);
            } else {
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, who) -> new ChestMenu(MenuType.GENERIC_9x1, id, inventory, new NestContainer(serverLevel, pos), 1),
                        Component.translatable("container.yukkuricraft.nest")));
            }
        }
        return InteractionResult.sidedSuccess(false);
    }

    // Who lives here, and why its easy place scores what it does
    private static void explainNest(ServerPlayer player, ServerLevel level, BlockPos pos) {
        GoheiReportPayload.send(player, YukkuriEntity.nestReport(level, pos, player));
    }
}

package yukkuricraft.gohei;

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
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.food.GrassQuality;
import yukkuricraft.nest.NestContainer;
import yukkuricraft.nest.NestStash;
import yukkuricraft.network.GoheiReportPayload;
import yukkuricraft.registry.ModBlocks;
import yukkuricraft.registry.ModItems;


// A shrine wand. What each click does is a rule registered with GoheiInteractions (the built-in rules are
// registerInteractions below), so a feature can claim a click without editing this class. Built in:
//  - Right-click a Yukkuri: open a window of what it knows (nest, hunger, pregnancy, breeding...) and turn on or off a
//    trail of particles showing its paths while you hold the gohei. See YukkuriEntity.inspect. Sneak + right-click a
//    Yukkuri: just the particles, no window.
//  - Left-click a Yukkuri: it forgets everything it has learned about the world (and isn't hurt).
//  - Right-click a nest (the nest block, or a carpet a Yukkuri lives on): open it like a chest (nine slots) to see
//    and change its food stash. Sneak + right-click instead opens the nest's report.
//  - Sneak + right-click grass: how soft it is (see GrassQuality).
//  - Right-click any other block: scan for nests within about 32 blocks (see NestScan).
//  - Sneak + right-click in the air: change what the path particles show (see TraceMode).
// The window's buttons are GoheiButtons.
@SuppressWarnings({"resource", "NullableProblems"}) // Level needs no closing; vanilla annotates its overrides
public class GoheiItem extends Item {
    private static final String MODE_KEY = "TraceMode";
    private static final String THEME_KEY = "GoheiTheme";

    public GoheiItem(Properties properties) {
        super(properties);
    }

    // Called once at startup
    public static void registerEvents() {
        NestScan.register();
        YukkuriEntity.registerGoheiSections();
        registerButtons();
        registerInteractions();
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isSpectator() || !stack.is(ModItems.GOHEI)) {
                return InteractionResult.PASS;
            }
            if (world.isClientSide()) {
                // the server decides; on this side a Yukkuri is never attacked with a gohei
                return entity instanceof YukkuriEntity ? InteractionResult.SUCCESS : InteractionResult.PASS;
            }
            boolean handled = player instanceof ServerPlayer serverPlayer && GoheiInteractions.dispatch(
                    new GoheiInteractions.Click(GoheiInteractions.Kind.ATTACK_ENTITY, serverPlayer, stack,
                            player.isShiftKeyDown(), entity, null));
            return handled ? InteractionResult.SUCCESS : InteractionResult.PASS; // success: not an attack
        });
    }

    private static void registerButtons() {
        GoheiButtons.register("paths", "Paths", "Show or hide its paths while you hold the gohei", 100,
                (player, yukkuri) -> yukkuri.togglePaths(player));
        GoheiButtons.register("mode", "Mode", "Change what the path particles show", 200,
                (player, yukkuri) -> cycleMode(player));
        GoheiButtons.register("theme", "Theme", "Change the window's colours (Marisa, Reimu...)", 900,
                (player, yukkuri) -> cycleTheme(player));
        GoheiTests.register(); // creative mode only
    }

    private static void registerInteractions() {
        GoheiInteractions.register(GoheiInteractions.Kind.USE_ON_ENTITY, 100, click -> {
            if (!(click.entity() instanceof YukkuriEntity yukkuri)) {
                return false;
            }
            if (click.sneaking()) {
                yukkuri.togglePaths(click.player()); // just the particles, no window
            } else {
                yukkuri.inspect(click.player());
            }
            return true;
        });
        GoheiInteractions.register(GoheiInteractions.Kind.ATTACK_ENTITY, 100, click -> {
            if (!(click.entity() instanceof YukkuriEntity yukkuri)) {
                return false;
            }
            yukkuri.forgetMemory(click.player());
            return true;
        });
        GoheiInteractions.register(GoheiInteractions.Kind.USE_IN_AIR, 100, click -> {
            if (!click.sneaking()) {
                return false;
            }
            cycleMode(click.player(), click.stack());
            return true;
        });
        // A nest block, or a carpet a Yukkuri lives on: its report (sneaking), or its stash like a chest
        GoheiInteractions.register(GoheiInteractions.Kind.USE_ON_BLOCK, 100, click -> {
            ServerLevel level = click.player().serverLevel();
            BlockPos pos = click.pos();
            if (pos == null || !click.sneaking() || !YukkuriEntity.isNestBlock(level.getBlockState(pos))) {
                return false;
            }
            GoheiReportPayload.send(click.player(), YukkuriEntity.nestReport(level, pos, click.player()));
            return true;
        });
        GoheiInteractions.register(GoheiInteractions.Kind.USE_ON_BLOCK, 200, click -> {
            ServerLevel level = click.player().serverLevel();
            BlockPos pos = click.pos();
            if (pos == null || !YukkuriEntity.isNestBlock(level.getBlockState(pos))) {
                return false;
            }
            boolean isNest = level.getBlockState(pos).is(ModBlocks.YUKKURI_NEST)
                    || !YukkuriEntity.getNestOccupants(level, pos).isEmpty()
                    || NestStash.get(level).hasAny(pos);
            if (!isNest) {
                click.player().displayClientMessage(Component.literal("No Yukkuri lives here."), true);
            } else {
                click.player().openMenu(new SimpleMenuProvider(
                        (id, inventory, who) -> new ChestMenu(MenuType.GENERIC_9x1, id, inventory, new NestContainer(level, pos), 1),
                        Component.translatable("container.yukkuricraft.nest")));
            }
            return true;
        });
        // Sneak + right-click on grass: how soft it is, and what a Yukkuri would get from it (see GrassQuality)
        GoheiInteractions.register(GoheiInteractions.Kind.USE_ON_BLOCK, 150, click -> {
            ServerLevel level = click.player().serverLevel();
            BlockPos pos = click.pos();
            GrassQuality.Report report = pos != null && click.sneaking() ? GrassQuality.inspect(level, pos) : null;
            if (report == null) {
                return false;
            }
            click.player().displayClientMessage(Component.literal(report.describe()), true);
            click.player().sendSystemMessage(Component.literal(report.breakdown()));
            return true;
        });
        // Anything else: scan for nests nearby (last, so every other rule gets the click first)
        GoheiInteractions.register(GoheiInteractions.Kind.USE_ON_BLOCK, 900, click -> {
            NestScan.start(click.player(), click.player().serverLevel());
            return true;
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

    // The colours this player's gohei window uses (Marisa if they aren't holding one)
    public static GoheiTheme themeOf(Player player) {
        ItemStack stack = player.getMainHandItem().is(ModItems.GOHEI) ? player.getMainHandItem()
                : player.getOffhandItem().is(ModItems.GOHEI) ? player.getOffhandItem() : null;
        return stack == null ? GoheiTheme.MARISA : GoheiTheme.byId(stack.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getString(THEME_KEY));
    }

    // The window's Theme button: the next colour scheme, kept on the gohei
    public static void cycleTheme(Player player) {
        ItemStack stack = player.getMainHandItem().is(ModItems.GOHEI) ? player.getMainHandItem()
                : player.getOffhandItem();
        if (!stack.is(ModItems.GOHEI)) {
            return;
        }
        GoheiTheme next = themeOf(player).next();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(THEME_KEY, next.id()));
        player.displayClientMessage(Component.literal("Gohei window: " + next.displayName()), true);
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
        if (level.isClientSide()) {
            return player.isShiftKeyDown() ? InteractionResultHolder.success(stack) : InteractionResultHolder.pass(stack);
        }
        boolean handled = player instanceof ServerPlayer serverPlayer && GoheiInteractions.dispatch(
                new GoheiInteractions.Click(GoheiInteractions.Kind.USE_IN_AIR, serverPlayer, stack,
                        player.isShiftKeyDown(), null, null));
        return handled ? InteractionResultHolder.sidedSuccess(stack, false) : InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (player.level().isClientSide()) {
            return target instanceof YukkuriEntity ? InteractionResult.sidedSuccess(true) : InteractionResult.PASS;
        }
        boolean handled = player instanceof ServerPlayer serverPlayer && GoheiInteractions.dispatch(
                new GoheiInteractions.Click(GoheiInteractions.Kind.USE_ON_ENTITY, serverPlayer, stack,
                        player.isShiftKeyDown(), target, null));
        return handled ? InteractionResult.sidedSuccess(false) : InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide() || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
        }
        GoheiInteractions.dispatch(new GoheiInteractions.Click(GoheiInteractions.Kind.USE_ON_BLOCK, player,
                context.getItemInHand(), player.isShiftKeyDown(), null, context.getClickedPos()));
        return InteractionResult.sidedSuccess(false);
    }
}

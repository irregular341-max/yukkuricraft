package yukkuricraft.item;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import yukkuricraft.block.ModBlocks;
import yukkuricraft.entity.NestContainer;
import yukkuricraft.entity.NestStash;
import yukkuricraft.entity.YukkuriEntity;

// A shrine wand.
//  - Right-click a Yukkuri: read out what it knows (nest, hunger, pregnancy...) and turn on or off a trail of
//    particles showing its paths while you hold the gohei. See YukkuriEntity.inspect.
//  - Right-click a nest (the nest block, or a carpet a Yukkuri lives on): open it like a chest (nine slots) to see
//    and change its food stash.
@SuppressWarnings({"resource", "NullableProblems"}) // Level needs no closing; vanilla annotates its overrides
public class GoheiItem extends Item {
    public GoheiItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (!(target instanceof YukkuriEntity yukkuri)) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            yukkuri.inspect(player);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!YukkuriEntity.isNestBlock(level.getBlockState(pos))) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel && context.getPlayer() instanceof ServerPlayer player) {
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
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}

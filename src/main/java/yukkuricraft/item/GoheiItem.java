package yukkuricraft.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import yukkuricraft.entity.YukkuriEntity;

// A shrine wand. Right-click a Yukkuri to read out what it knows (nest, hunger, pregnancy...) and to turn
// on or off a trail of particles showing its paths while you hold the gohei. See YukkuriEntity.inspect.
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
}

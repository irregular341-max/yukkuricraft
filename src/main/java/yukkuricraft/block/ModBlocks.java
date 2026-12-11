package yukkuricraft.block;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import yukkuricraft.Yukkuricraft;

public class ModBlocks {
    // A carpet-shaped bed of straw. Yukkuri place it themselves; a player can place any carpet instead.
    public static final Block YUKKURI_NEST = Registry.register(
            BuiltInRegistries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "yukkuri_nest"),
            new CarpetBlock(BlockBehaviour.Properties.of()
                    .strength(0.1f)
                    .sound(SoundType.GRASS)
                    .pushReaction(PushReaction.DESTROY)));

    // Calling this makes sure the class (and so the block above) loads at startup
    public static void register() {
    }
}

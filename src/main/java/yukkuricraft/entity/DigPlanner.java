package yukkuricraft.entity;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

// What a Yukkuri is able to dig (when it builds a nest, see BuildNestGoal and DigWork)
public final class DigPlanner {
    private DigPlanner() {
    }

    // Dirt, grass, podzol, mud..., plus farmland and dirt paths
    @SuppressWarnings("BooleanMethodIsAlwaysInverted") // callers all ask "can't it be dug?"
    public static boolean isDiggable(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH);
    }
}

package yukkuricraft.food;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.YukkuriEntity;

import java.util.HashMap;
import java.util.Map;

// What every food is worth to a Yukkuri: one place, so balancing the diet means editing a few lines here.
//
// Anything that isn't listed gets a default: food items give their vanilla nutrition (at least 1), items in the
// yukkuri_edible tag give 1 (and count as grass and plants), items in yukkuri_inedible give nothing. Items in the
// yukkuri_sweets tag are sweet by default (DEFAULT_SWEETNESS). To make one thing special, register it:
//     register(Items.CAKE, 8, 30);                         // item, hunger it fills, sweetness
//     register(Items.FERN, 1, 0, 4, Flavor.GRASS);         // ... bitterness, and the kind of food it is
// An item listed here is eaten even if it has no food properties (a cake item, say), unless it is inedible.
public final class YukkuriFoods {
    public static final int DEFAULT_SWEETNESS = 10; // a tagged sweet with no entry of its own
    private static final int GRASS_BITTERNESS = 4;

    private static final Map<Item, FoodValue> OVERRIDES = new HashMap<>();

    static {
        // Sweets: fill more than they do for a person, and the sweeter, the happier it is
        register(Items.SWEET_BERRIES, 3, 10, 0, Flavor.FRUIT);
        register(Items.GLOW_BERRIES, 3, 10, 0, Flavor.FRUIT);
        register(Items.SUGAR, 2, 15);
        register(Items.COOKIE, 4, 20, 0, Flavor.GRAIN);
        register(Items.PUMPKIN_PIE, 8, 20);
        register(Items.HONEY_BOTTLE, 6, 25);
        register(Items.CAKE, 8, 30, 0, Flavor.GRAIN);
        // Proper meals
        register(Items.BREAD, 6, 0, 0, Flavor.GRAIN);
        register(Items.BAKED_POTATO, 6, 0, 0, Flavor.VEGETABLE);
        // The rest keep their vanilla nutrition but belong to a kind, so they can be liked or disliked
        register(Items.APPLE, 4, 0, 0, Flavor.FRUIT);
        register(Items.MELON_SLICE, 2, 0, 0, Flavor.FRUIT);
        register(Items.CARROT, 3, 0, 0, Flavor.VEGETABLE);
        register(Items.POTATO, 1, 0, 0, Flavor.VEGETABLE);
        register(Items.BEETROOT, 1, 0, 0, Flavor.VEGETABLE);
        // Grass is bitter, and eating it toughens a tongue
        register(Items.SHORT_GRASS, 1, 0, GRASS_BITTERNESS, Flavor.GRASS);
        register(Items.TALL_GRASS, 1, 0, GRASS_BITTERNESS, Flavor.GRASS);
        register(Items.FERN, 1, 0, GRASS_BITTERNESS, Flavor.GRASS);
        register(Items.LARGE_FERN, 1, 0, GRASS_BITTERNESS, Flavor.GRASS);
    }

    private YukkuriFoods() {
    }

    public static void register(Item item, int hunger, int sweetness) {
        register(item, hunger, sweetness, 0, null);
    }

    public static void register(Item item, int hunger, int sweetness, int bitterness, @Nullable Flavor flavor) {
        OVERRIDES.put(item, new FoodValue(hunger, sweetness, bitterness, flavor));
    }

    // What this item is worth when eaten (NONE if it isn't food to a Yukkuri)
    public static FoodValue of(ItemStack stack) {
        if (stack.isEmpty() || stack.is(YukkuriEntity.INEDIBLE)) {
            return FoodValue.NONE;
        }
        FoodValue listed = OVERRIDES.get(stack.getItem());
        if (listed != null) {
            return listed;
        }
        int sweetness = stack.is(YukkuriEntity.SWEETS) ? DEFAULT_SWEETNESS : 0;
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            return new FoodValue(Math.max(1, food.nutrition()), sweetness);
        }
        return stack.is(YukkuriEntity.EDIBLE) ? new FoodValue(1, sweetness, 0, Flavor.GRASS) : FoodValue.NONE;
    }

    // What a block it breaks and eats is worth: crops 2, other edible plants 1 (grass is bitter), nothing else
    public static FoodValue of(BlockState state) {
        if (state.is(BlockTags.CROPS)) {
            return new FoodValue(2, 0, 0, Flavor.VEGETABLE);
        }
        if (!state.is(YukkuriEntity.EDIBLE_BLOCKS)) {
            return FoodValue.NONE;
        }
        Block block = state.getBlock();
        boolean grass = block == Blocks.SHORT_GRASS || block == Blocks.TALL_GRASS
                || block == Blocks.FERN || block == Blocks.LARGE_FERN;
        return new FoodValue(1, 0, grass ? GRASS_BITTERNESS : 0, Flavor.GRASS);
    }
}

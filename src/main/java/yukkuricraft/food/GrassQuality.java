package yukkuricraft.food;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import yukkuricraft.registry.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// How soft the grass is, and what a Yukkuri gets when it breaks some. There is no new grass block: each vanilla grass
// plant has a softness S (0 to 1), and every item it drops is soft, firm or hard grass by chance. To a Yukkuri soft
// grass tastes sweet and hard grass bitter (see YukkuriFoods). Only Yukkuri get these drops: players breaking grass get
// the normal ones.
//
//   S = what kind of plant it is + its surroundings + the patch it is in, kept between 0 and 1.
//   Each item: soft S x S, firm 2 x S x (1 - S), hard (1 - S) x (1 - S).
//
// To add a plant (a modded one, say), add a line to PLANTS.
public final class GrassQuality {
    public enum Grade {
        SOFT("soft"), FIRM("firm"), HARD("hard");

        private final String label;

        Grade(String label) {
            this.label = label;
        }

        public String label() {
            return this.label;
        }

        public Item item() {
            return switch (this) {
                case SOFT -> ModItems.SOFT_GRASS;
                case FIRM -> ModItems.FIRM_GRASS;
                case HARD -> ModItems.HARD_GRASS;
            };
        }
    }

    // A kind of plant: how soft it starts out, and how many items it drops (min to max)
    private record Plant(Block block, float base, int minDrops, int maxDrops) {
    }

    private static final List<Plant> PLANTS = List.of(
            new Plant(Blocks.SHORT_GRASS, 0.60f, 1, 2),
            new Plant(Blocks.TALL_GRASS, 0.40f, 2, 4),
            new Plant(Blocks.FERN, 0.30f, 1, 2),
            new Plant(Blocks.LARGE_FERN, 0.30f, 2, 4));

    // Surroundings
    private static final int NEAR_WATER = 4;          // blocks
    private static final int FAR_WATER = 8;
    private static final float WATER_BONUS = 0.15f;   // water or wet farmland close by
    private static final int SHADE_LIGHT = 12;        // sky light below this counts as shade
    private static final float SHADE_BONUS = 0.10f;
    private static final float RAIN_BONUS = 0.05f;
    private static final float HARSH_MALUS = 0.10f;   // a cold biome, or no water anywhere near
    private static final float COLD_BELOW = 0.15f;    // biome temperature
    // Patches: smooth noise over cells of this many blocks, up to this much either way
    private static final double PATCH_SIZE = 16.0;
    private static final float PATCH_RANGE = 0.2f;

    // The pieces of a softness score, for the gohei and for tuning
    public record Report(String plant, float base, float water, float shade, float rain, float harsh, float patch,
                         float softness) {
        // Chances of each grade for one dropped item
        public float[] odds() {
            return GrassQuality.odds(this.softness);
        }

        public String describe() {
            float[] odds = this.odds();
            return String.format(Locale.ROOT, "%s softness %.2f: %d%% soft, %d%% firm, %d%% hard", this.plant,
                    this.softness, Math.round(odds[0] * 100), Math.round(odds[1] * 100), Math.round(odds[2] * 100));
        }

        public String breakdown() {
            return String.format(Locale.ROOT, "plant %.2f, water %+.2f, shade %+.2f, rain %+.2f, harsh %+.2f, patch %+.2f",
                    this.base, this.water, this.shade, this.rain, -this.harsh, this.patch);
        }
    }

    private GrassQuality() {
    }

    private static Plant plantOf(BlockState state) {
        for (Plant plant : PLANTS) {
            if (state.is(plant.block)) {
                return plant;
            }
        }
        return null;
    }

    public static boolean isGrassPlant(BlockState state) {
        return plantOf(state) != null;
    }

    // A tall plant is two blocks: the lower one is the one that counts (so drops aren't doubled)
    public static BlockPos base(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoublePlantBlock && state.hasProperty(DoublePlantBlock.HALF)
                && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return pos;
    }

    // The softness of the grass plant at this spot (null if there isn't one)
    public static Report inspect(Level level, BlockPos pos) {
        BlockPos base = base(level, pos);
        BlockState state = level.getBlockState(base);
        Plant plant = plantOf(state);
        if (plant == null) {
            return null;
        }
        int water = nearestWater(level, base, FAR_WATER);
        float waterBonus = water >= 0 && water <= NEAR_WATER ? WATER_BONUS : 0.0f;
        float shade = level.getBrightness(LightLayer.SKY, base) < SHADE_LIGHT ? SHADE_BONUS : 0.0f;
        float rain = level.isRaining() ? RAIN_BONUS : 0.0f;
        boolean cold = level.getBiome(base).value().getBaseTemperature() < COLD_BELOW;
        float harsh = cold || water < 0 ? HARSH_MALUS : 0.0f;
        long seed = level instanceof ServerLevel serverLevel ? serverLevel.getSeed() : 0L;
        float patch = (float) patchNoise(seed, base.getX(), base.getZ()) * PATCH_RANGE;
        float softness = Mth.clamp(plant.base + waterBonus + shade + rain - harsh + patch, 0.0f, 1.0f);
        return new Report(state.getBlock().getName().getString(), plant.base, waterBonus, shade, rain, harsh, patch,
                softness);
    }

    // Chances of {soft, firm, hard} for one item
    public static float[] odds(float softness) {
        return new float[]{softness * softness, 2.0f * softness * (1.0f - softness),
                (1.0f - softness) * (1.0f - softness)};
    }

    public static Grade roll(RandomSource random, float softness) {
        float[] odds = odds(softness);
        float roll = random.nextFloat();
        if (roll < odds[0]) {
            return Grade.SOFT;
        }
        return roll < odds[0] + odds[1] ? Grade.FIRM : Grade.HARD;
    }

    // What a Yukkuri gets from breaking this plant: several items, each soft, firm or hard, as stacks per kind
    public static List<ItemStack> drops(Level level, BlockPos pos, RandomSource random) {
        List<ItemStack> result = new ArrayList<>();
        Report report = inspect(level, pos);
        Plant plant = plantOf(level.getBlockState(base(level, pos)));
        if (report == null || plant == null) {
            return result;
        }
        int count = plant.minDrops + random.nextInt(plant.maxDrops - plant.minDrops + 1);
        int[] counts = new int[Grade.values().length];
        for (int i = 0; i < count; i++) {
            counts[roll(random, report.softness).ordinal()]++;
        }
        for (Grade grade : Grade.values()) {
            if (counts[grade.ordinal()] > 0) {
                result.add(new ItemStack(grade.item(), counts[grade.ordinal()]));
            }
        }
        return result;
    }

    // One bite of grass eaten where it grows: its grade, by the same chances
    public static Grade bite(Level level, BlockPos pos, RandomSource random) {
        Report report = inspect(level, pos);
        return report == null ? Grade.FIRM : roll(random, report.softness);
    }

    // Distance to the nearest water (or wet farmland) within the radius, or -1 if there is none. Stops looking
    // further than it has to: the search is small, and only runs when grass is broken or inspected.
    private static int nearestWater(Level level, BlockPos origin, int radius) {
        double best = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    double distance = dx * dx + dz * dz + dy * dy;
                    if (distance >= best || distance > radius * radius) {
                        continue;
                    }
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = level.getBlockState(cursor);
                    boolean wet = state.getFluidState().is(FluidTags.WATER)
                            || (state.is(Blocks.FARMLAND) && state.getValue(FarmBlock.MOISTURE) > 0);
                    if (wet) {
                        best = distance;
                    }
                }
            }
        }
        return best == Double.MAX_VALUE ? -1 : (int) Math.round(Math.sqrt(best));
    }

    // Smooth noise from -1 to 1: random values at the corners of 16-block cells, blended smoothly between them.
    // (Not a hash of each block, which would be speckle: this gives patches a herd can learn and come back to.)
    private static double patchNoise(long seed, int x, int z) {
        double fx = x / PATCH_SIZE;
        double fz = z / PATCH_SIZE;
        int x0 = Mth.floor(fx);
        int z0 = Mth.floor(fz);
        double tx = smooth(fx - x0);
        double tz = smooth(fz - z0);
        double top = Mth.lerp(tx, corner(seed, x0, z0), corner(seed, x0 + 1, z0));
        double bottom = Mth.lerp(tx, corner(seed, x0, z0 + 1), corner(seed, x0 + 1, z0 + 1));
        return Mth.lerp(tz, top, bottom);
    }

    private static double smooth(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double corner(long seed, int x, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return ((h >>> 11) / (double) (1L << 53)) * 2.0 - 1.0;
    }
}

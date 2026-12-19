package yukkuricraft.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import yukkuricraft.Yukkuricraft;
import yukkuricraft.easy.EasyMeter;
import yukkuricraft.easy.EasyModifiers;
import yukkuricraft.entity.ai.AvoidPoopGoal;
import yukkuricraft.entity.ai.BuildNestGoal;
import yukkuricraft.food.Flavor;
import yukkuricraft.food.FoodValue;
import yukkuricraft.food.GrassQuality;
import yukkuricraft.food.Taste;
import yukkuricraft.food.YukkuriFoods;
import yukkuricraft.entity.ai.CollectFoodGoal;
import yukkuricraft.entity.ai.DisperseGoal;
import yukkuricraft.entity.ai.DrinkWaterGoal;
import yukkuricraft.entity.ai.EatBlocksGoal;
import yukkuricraft.entity.ai.EatDroppedFoodGoal;
import yukkuricraft.entity.ai.EatStashGoal;
import yukkuricraft.entity.ai.ExploreForFoodGoal;
import yukkuricraft.entity.ai.FeedYoungGoal;
import yukkuricraft.entity.ai.PoopGoal;
import yukkuricraft.entity.ai.FollowCompanionGoal;
import yukkuricraft.entity.ai.GoHomeGoal;
import yukkuricraft.entity.ai.GoToNestGoal;
import yukkuricraft.entity.ai.LeaveWaterGoal;
import yukkuricraft.entity.ai.RevisitFoodGoal;
import yukkuricraft.entity.ai.SeekShelterFromRainGoal;
import yukkuricraft.entity.ai.StoreFoodGoal;
import yukkuricraft.gohei.GoheiButtons;
import yukkuricraft.gohei.GoheiItem;
import yukkuricraft.gohei.GoheiSections;
import yukkuricraft.gohei.TraceMode;
import yukkuricraft.lineage.Lineage;
import yukkuricraft.lineage.LineageStat;
import yukkuricraft.lineage.LineageStats;
import yukkuricraft.map.Abundance;
import yukkuricraft.map.ExploredMap;
import yukkuricraft.map.FoodSite;
import yukkuricraft.map.WaypointMap;
import yukkuricraft.nest.EasyPlace;
import yukkuricraft.nest.NestQuality;
import yukkuricraft.nest.NestStash;
import yukkuricraft.network.GoheiReport;
import yukkuricraft.network.GoheiReportPayload;
import yukkuricraft.registry.ModEntities;
import yukkuricraft.registry.ModItems;
import yukkuricraft.registry.ModSounds;
import yukkuricraft.network.GoheiReport.Entry;

// Life stages: Pakokuri (newborn) -> Pkokuri (baby) -> Yukkuri (adult).
// Babies start at age -24000 and count up to 0 (adult). At best pace the newborn stage takes 4 in-game days and the
// adolescent stage another 4 (see NEWBORN_BEST_TICKS and ADOLESCENT_BEST_TICKS).
@SuppressWarnings({"resource", "NullableProblems"}) // Level needs no closing; vanilla annotates its overrides
public class YukkuriEntity extends Animal implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.yukkuri.idle");
    private static final RawAnimation HOP = RawAnimation.begin().thenLoop("animation.yukkuri.hop");
    // 1.5 seconds long (PoopGoal.ANIMATION_TICKS). It must be in every stage's animation file.
    // The dance the young have to do before they can poop properly (PoopGoal.DANCE_TICKS long, 4 seconds)
    private static final RawAnimation POO_POO_DANCE = RawAnimation.begin().thenPlay("animation.yukkuri.poopoo_dance");
    private static final RawAnimation POOPING = RawAnimation.begin().thenPlay("animation.yukkuri.pooping");

    // Rain damage: RAIN_DAMAGE health every RAIN_DAMAGE_INTERVAL ticks (20 ticks = 1 second)
    private static final int RAIN_DAMAGE_INTERVAL = 40;
    private static final float RAIN_DAMAGE = 1.0f;

    // Newborn (Pakokuri) while age is below this: the first 6000 ticks = 5 minutes of babyhood
    private static final int NEWBORN_AGE_THRESHOLD = -18000;
    private static final float NEWBORN_HITBOX_SCALE = 0.3f; // vanilla babies are 0.5

    // What changes with each life stage. Speed: vanilla pig = 0.25, cow = 0.2. Health: 2 = 1 heart.
    private enum Stage {
        NEWBORN("Pakokuri (newborn)", "pakokuri", 0.1, 1.0, 1.0),
        BABY("Pkokuri (baby)", "pkokuri", 0.15, 3.0, 1.0),
        ADULT("Yukkuri (adult)", "yukkuri", 0.2, 6.0, 3.0);

        final String label;
        final String animation; // which animation file the client uses
        final double speed;
        final double health;
        final double safeFall; // blocks it can fall without being hurt: a baby is hurt by a fall of two blocks

        Stage(String label, String animation, double speed, double health, double safeFall) {
            this.label = label;
            this.animation = animation;
            this.speed = speed;
            this.health = health;
            this.safeFall = safeFall;
        }
    }

    private static final int TICKS_PER_DAY = 24000;

    // Hunger bar: 0 = starving, MAX_HUNGER = full. A full bar lasts a baby one day and an adult three days
    // (a day is 24000 ticks), so adults lose 1 point every 3600 ticks and babies every 1200. At 0 it starves.
    private static final int MAX_HUNGER = 20;
    private static final int ADULT_HUNGER_DECAY_TICKS = 3 * TICKS_PER_DAY / MAX_HUNGER;
    private static final int BABY_HUNGER_DECAY_TICKS = TICKS_PER_DAY / MAX_HUNGER;
    private static final int STARVE_DAMAGE_INTERVAL = 80;   // at hunger 0 it loses 1 health this often, like a starving player
    private static final float STARVE_DAMAGE = 1.0f;
    // Babies grow up slowly: at best pace (well fed) a newborn takes 4 in-game days to become an adolescent and an
    // adolescent another 4 to become an adult. Eating doesn't speed that up. A hungry baby grows slower still: full (FULL_HUNGER) is the normal pace, and it drops
    // steadily to STARVING_GROWTH_FACTOR of that when it's starving.
    private static final int BABY_AGE_SPAN = 24000;           // age ticks from birth to adult
    private static final int NEWBORN_BEST_TICKS = 96000;      // 4 in-game days
    private static final int ADOLESCENT_BEST_TICKS = 96000;   // 4 in-game days
    private static final float STARVING_GROWTH_FACTOR = 0.2f;

    // Items a Yukkuri will eat besides anything with food properties: edit data/yukkuricraft/tags/item/yukkuri_edible.json
    public static final TagKey<Item> EDIBLE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "yukkuri_edible"));
    // Treats (sweet berries, cake, cookies, sugar...): adults eat these whenever they can, even when full, and parents
    // feed them to the little ones first. The list is data/yukkuricraft/tags/item/yukkuri_sweets.json.
    public static final TagKey<Item> SWEETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "yukkuri_sweets"));

    // Items a Yukkuri never eats even though they're food (bean paste is what Yukkuri are made of):
    // data/yukkuricraft/tags/item/yukkuri_inedible.json
    public static final TagKey<Item> INEDIBLE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "yukkuri_inedible"));

    // Blocks a Yukkuri will break and eat (crops are always included): data/yukkuricraft/tags/block/yukkuri_edible_blocks.json
    public static final TagKey<Block> EDIBLE_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "yukkuri_edible_blocks"));

    // A Yukkuri counts as "full" (ready to breed) from this hunger value up
    private static final int FULL_HUNGER = 16;

    // Reproduction: litter of 1 to 5. These are the weights for 1, 2, 3, 4 and 5 babies, so 3 is the most common.
    private static final int[] LITTER_WEIGHTS = {10, 20, 40, 20, 10};
    // Pregnancy: after mating, one parent carries the litter and waits at the nest until the birth.
    // Both parents lose BREEDING_COST_BASE hunger at conception; the mother loses PER_BABY more per baby at birth.
    private static final int BREEDING_COST_BASE = 3;
    private static final int BREEDING_COST_PER_BABY = 1;
    private static final int GESTATION_TICKS = 48000;        // 2 in-game days
    private static final int PREGNANCY_MIN_HUNGER = 8;       // the pregnancy only advances while at least this well fed
    private static final double PREGNANT_SPEED_FACTOR = 0.6; // a pregnant Yukkuri (out hunting for want of a partner) walks this much of its normal speed
    private static final int HUNTER_ODDS = 3;                 // born hunters to non-hunters: 3 to 1
    private static final int PREGNANT_HUNGER_FACTOR = 2;     // a pregnant Yukkuri gets hungry this many times faster
    private static final int OVERDUE_BIRTH_TICKS = 2400;     // gives birth wherever it is if it can't get to the nest
    public static final int MAX_LITTERS = 2;             // a nest raises at most this many litters at a time
    private static final int POSTPARTUM_TICKS = 6000;        // after the birth it may still eat from the stash

    // Carrying: most items in hand. Marisa carries more while she's wearing her hat.
    private static final int HAT_CARRY_BONUS = 16;
    // Grass dango are batched up: it carries them home once it has this many, or after a pause
    private static final int DANGO_BATCH = 4;
    private static final int DANGO_STORE_DELAY = 200;

    // Water hurts: this much damage every interval while in water (rain has its own, gentler setting)
    private static final int WATER_DAMAGE_INTERVAL = 20;
    private static final float WATER_DAMAGE = 2.0f;

    // Food stash at the nest: kept with the world in NestStash (not as item entities, so nothing can cull it).
    // Babies eat from it. Adults only do when nearly starving, pregnant or just given birth.
    public static final int CARRY_LIMIT = 8;            // most items carried in one trip
    private static final double MUNCH_HOME_DISTANCE_SQR = 64.0; // farther than 8 blocks from the nest: carry food home
    private static final long NO_FOOD_STASH_TICKS = 3600;   // hungry and this long without finding anything to eat: it goes to the stash (3 minutes)
    private static final int PERIODIC_FEED_HUNGER = 10;   // a lone parent comes back to feed once a baby is this hungry
    private static final int STASH_CAPACITY = 48;       // stop collecting once the stash holds this many items
    private static final int STARVING_HUNGER = 4;       // adults may eat from the stash at or below this
    private static final int HAUL_EAT_HUNGER = FULL_HUNGER; // at home, an adult tops up from its own haul until this full

    // Abandoning a home it can't get back to: after this long without finding any way there, it gives up on it
    private static final int DIG_BLOCKS_PER_HUNGER = 2;     // digging two blocks costs a point of hunger
    private static final int ABANDON_AFTER_TICKS = 1200;    // 60 seconds
    private static final int HOME_FAIL_GAP_TICKS = 200;     // a pause this long between failures starts the count again
    private static final int ABANDONED_MEMORY_TICKS = 12000; // it won't take an abandoned nest back for 10 minutes

    // Newborns (Pakokuri) stay within this many blocks of the nest they were born at. Nobody older has a
    // leash: adolescents and adults roam as far as they like, because the trail they leave leads them home.
    private static final int BABY_LEASH_RADIUS = 3;
    // A young adult may not settle closer than this to the nest it was born at: it has to go and find new
    // territory. See DisperseGoal.
    private static final double DISPERSAL_DISTANCE = 32.0;
    // How far a Yukkuri can plan a walking path in one go: 16 blocks normally (farther trips go along waypoints),
    // but 48 while it rains, so it can get to cover or home from further away.
    private static final double PATHFINDING_RANGE = 16.0;
    private static final double RAIN_PATHFINDING_RANGE = 48.0;
    // Night, as a time of day in ticks (0 = sunrise, 6000 = noon, 12000 = sunset, 18000 = midnight).
    // With a nest, Yukkuri head home from NIGHT_START and stay until NIGHT_END.
    private static final long NIGHT_START = 12500;
    private static final long NIGHT_END = 23500;

    // Waypoints: while it moves around, a Yukkuri remembers landmarks every few blocks and which ones it walked
    // between. Going home (or anywhere else it's been) it finds the shortest chain of landmarks and walks from
    // one to the next, finding its own way between them. See WaypointMap.
    private static final int WAYPOINT_INTERVAL = 5;            // ticks between waypoint updates
    private static final double WAYPOINT_SPACING_SQR = 36.0;   // a new waypoint every 6 blocks
    private static final double WAYPOINT_LINK_MAX_SQR = 144.0; // only link waypoints 12 blocks apart or less (it can only path 16)
    private static final double WAYPOINT_REACHED_SQR = 9.0;    // within 3 blocks of a waypoint counts as reached
    private static final int STASH_CHECK_INTERVAL = 20;        // how long a look at "does the stash need food?" is trusted
    private static final int PATHING_CHECK_INTERVAL = 10;      // how often it checks whether its pathing range should change
    private static final int ROUTE_STALE_TICKS = 40;           // a route nobody has walked for this long is dropped
    private static final int ROUTE_REPLAN_TICKS = 100;         // plan the route again this often
    private static final double ROUTE_START_RADIUS_SQR = 256.0; // look for a waypoint to start from within 16 blocks
    private static final double ROUTE_TARGET_RADIUS_SQR = 144.0; // and ones within 12 blocks of the destination to finish at
    private static final double ANCHOR_NEAR_SQR = 16.0;        // a hunting ground gets its waypoint when it is within 4 blocks of it
    private static final double ANCHOR_RADIUS_SQR = 4.0;       // ...unless there is already a waypoint within 2 blocks
    private static final double WAYPOINT_CORNER_MIN_SQR = 4.0; // a corner waypoint needs the last one to be 2+ blocks back
    private static final int ROUTE_STUCK_TICKS = 100;          // no headway toward the next waypoint for 5 seconds: cut the link
    private static final double BLOCKED_LINK_CUT_SQR = 36.0;   // waypoints within 6 blocks of it that link to the unreachable one lose the link
    private static final int ROUTE_END_CANDIDATES = 6;         // waypoints near the destination to compare
    private static final int ROUTE_END_REJECT_TICKS = 2400;    // a waypoint that led to a dead stop is not used to finish at for 2 minutes
    // A waypoint within WaypointMap.MERGE_RADIUS_SQR (5 blocks) may be the same place, but only if
    private static final double MAZE_DETOUR_FACTOR = 1.5;      // ...if the walk to it isn't much longer than
    private static final double MAZE_DETOUR_SLACK = 2.0;       //    the straight line (a wall in between means a long walk)
    private static final int REJECT_CACHE_TICKS = 60;          // don't re-check a waypoint it just ruled out
    private static final int NODE_AVOID_TICKS = 600;           // a waypoint it couldn't reach is skipped this long
    private static final int MAX_NODE_FAILURES = 3;            // ...and forgotten after this many failures
    private static final int ROUTE_START_CANDIDATES = 5;       // waypoints to compare when choosing where to start
    private static final double HOME_CLOSE_SQR = 16.0;         // within 4 blocks of home it just walks there directly

    // Exploring: which cells of the world it has been to, and for how long that counts
    private static final int EXPLORE_CHECK_INTERVAL = 20;
    private static final long EXPLORED_EXPIRY = 36000;         // 30 minutes, then the area is worth another look
    private static final long DEAD_END_EXPIRY = 5 * 24000L;    // dead ends and blocked-off areas are remembered for 5 days
    private static final double DEAD_END_LABEL_RANGE_SQR = 144.0; // a dead end is labelled on the waypoint within 12 blocks
    private static final int EXPLORE_RADIUS_CELLS = 10;        // explores up to this many cells (12 blocks each) from home

    // Food memory: places a Yukkuri has found food, so it (and its mate) can come back
    private static final int MAX_FOOD_SITES = 8;            // it remembers this many places; the worst are forgotten
    private static final double SITE_MERGE_RADIUS_SQR = 36.0; // finds within 6 blocks count as the same place
    private static final double TRIP_MIN_DISTANCE = 10.0;   // nearer than this, the normal food goals handle it
    private static final int TRIP_HUNGER = 10;              // at or below this, a hungry adult sets off for food
    private static final long SITE_BLOCKED_REST_TICKS = 1200;   // rest after a trip that couldn't get there (1 minute)
    private static final int SITE_LOOK_RANGE = 8;               // how far from a hunting ground it checks for food
    private static final int SITE_LOOK_HEIGHT = 3;
    private static final long SOME_RETURN_WAIT_TICKS = 12000;    // a ground with only a little left is left to grow back for half a day
    private static final double LOTS_SCORE_BONUS = 3.0;          // grounds with lots of food are favoured...
    private static final double LOTS_AND_LOTS_SCORE_BONUS = 6.0; // ...and ones with lots and lots even more
    private static final int EAT_CARRIED_INTERVAL = 20;         // a hungry Yukkuri checks its hands this often
    private static final int INVITE_TICKS = 1200;               // a partner has a minute to take up an invitation
    private static final double INVITE_RANGE_SQR = 576.0;        // ...if it is within 24 blocks to hear it
    // After an uneasy experience heavy enough (the uneasy memories add up to this much), it poops almost at once, on the
    // spot, to feel better. It needs something in it to do that, and not to have gone in the last minute.
    private static final float STRESS_POOP_WEIGHT = 10.0f;    // one attack, or a deep grief
    private static final float STRESS_POOP_MIN_BOWEL = 3.0f;  // hunger points of food it has eaten and not yet pooped
    private static final int STRESS_POOP_COOLDOWN = 1200;     // ticks since it last pooped
    private static final float POOP_RELIEF_SHOCK = 6.0f;      // easy it gains the moment it has gone
    // Pooping properly. The young (ako and ko) have to do the poo poo dance first, or they are constipated: a ko can
    // do it alone, an ako only sometimes (SOLO_DANCE_CHANCE) and otherwise needs a parent close by. An adult has to
    // have drunk enough water.
    private static final float SOLO_DANCE_CHANCE = 0.3f;
    private static final double PARENT_HELP_RADIUS_SQR = 100.0; // 10 blocks
    public static final float MAX_HYDRATION = 100.0f;
    public static final float THIRSTY_BELOW = 50.0f;        // an adult goes looking for water
    private static final float POOP_HYDRATION = 30.0f;      // an adult needs at least this to poop properly
    private static final float HYDRATION_LOSS = 0.1f;       // per second (from full to constipated in about 12 minutes)
    // Anti-easiness syndrome: at zero easy an adult or ko can do nothing until its easy climbs back to the recovery
    // level. An ako doesn't last that long: it poops itself to death after this many seconds at zero.
    private static final int RECOVER_EASY = 10;
    private static final int AKO_DEATH_SECONDS = 5;
    // Dirtiness: what makes a Yukkuri dirty (see makeDirty), and what keeps it clean. At home a little wears off by
    // itself; lick-lick will clean it properly (see clean). Past FILTHY it is a mess, and easy suffers (EasyConditions.DIRTY).
    public static final float MAX_DIRT = 100.0f;
    public static final float FILTHY = 60.0f;
    private static final float DIRT_POOP = 3.0f;            // any poop
    private static final float DIRT_POOP_DESPERATE = 15.0f; // one it couldn't hold in: it went where it stood
    private static final float DIRT_POOP_ON_THE_SPOT = 7.0f; // an upset one, with no time to pick a spot
    private static final float DIRT_PER_PASTE_SECOND = 5.0f; // standing in bean paste
    private static final double PASTE_TOUCH_RADIUS = 1.5;
    private static final float DIRT_PER_MUD_SECOND = 2.0f;
    private static final float DIRT_PER_BLOCK_DUG = 3.0f;
    private static final float DIRT_PER_SWEETNESS = 0.15f;  // sticky sweets: a cake slice (30) adds 4.5
    private static final float DIRT_AT_HOME_LOSS = 0.05f;   // per second, at home
    private static final float POOP_THRESHOLD = 10.0f;     // it needs to go after eating this much
    private static final float DESPERATE_FACTOR = 1.5f;     // and can't wait any longer at this much
    private static final float MAX_BOWEL = POOP_THRESHOLD * 3.0f;
    private static final int HOME_PLACE_CACHE_TICKS = 100;
    private static final float TASTE_NOTICED = 0.1f;      // a taste weaker than this doesn't change its mood
    private static final float MAX_TASTE_STRENGTH = 3.0f;
    private static final float TASTE_TIE = 0.5f;          // foods this close in taste count as equally good
    private static final int HUNGER_WARN = 8;                  // the gohei colours hunger at or below this yellow
    private static final int HUNGER_BAD = 3;                   // and at or below this red
    private static final int MAX_GROUNDS_SHOWN = 5;             // the gohei lists this many hunting grounds
    private static final int MEMORY_TIDY_INTERVAL = 1200;        // tidies its map memory this often (1 minute)
    private static final int MEMORY_TIDY_TESTS = 40;             // waypoint pairs checked for merging per tidy-up
    private static final int MAX_SITE_FAILS = 3;            // a site that comes up empty this many times in a row is forgotten
    private static final long SITE_BACKOFF_TICKS = 3600;    // first wait after coming up empty; it doubles each time

    // Breeding on their own: how often (in ticks) a ready pair checks whether to start courting
    private static final int AUTO_BREED_INTERVAL = 100;

    // Nests: any carpet or nest block counts, plus anything you add to this tag. It needs a roof above it.
    public static final TagKey<Block> NEST_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Yukkuricraft.MOD_ID, "nest_blocks"));
    private static final int NEST_SEARCH_RADIUS = 10;     // blocks sideways when looking for an unclaimed nest
    private static final int NEST_SEARCH_HEIGHT = 3;      // blocks up and down
    public static final int BURROW_SEARCH_RANGE = 8;      // how far it looks for a hillside to dig a burrow into
    public static final int BURROW_SEARCH_HEIGHT = 2;
    private static final double OWN_HOME_IGNORE_SQR = 36.0; // within 6 blocks of its own nest is "home", not a hunting ground
    private static final int BUILD_MIN_HUNGER = 10;       // too hungry to dig a burrow below this
    private static final int PAIR_RADIUS = 12;           // two nestless adults of different types this close pair up
    private static final int JOIN_SEARCH_RADIUS = 32;     // how far to look for a nest with a free place
    private static final int NEST_LOOKUP_RADIUS = 48;     // how far to look for a nest's residents
    private static final int NEST_MIN_SPACING = 8;        // nests must be at least this far apart
    private static final int NEST_SWAP_CHECK_INTERVAL = 200; // a lone adult looks for a better nest to move to this often (a multiple of the nest check)
    private static final int NEST_CHECK_INTERVAL = 40;    // ticks between nest checks (2 seconds)
    private static final double BREEDING_NEST_RADIUS = 6; // both parents must be this close to the nest

    private int hunger = MAX_HUNGER / 2;
    private final EasyMeter easyMeter = new EasyMeter();
    @Nullable
    private EasyPlace homePlace;                  // the room around its home, worked out now and then (see getHomePlace)
    @Nullable
    private BlockPos homePlaceFor;
    private int homePlaceTick;
    private float bowel;                          // what it has eaten and not yet pooped (hunger points)
    private int lastPoopTick = -STRESS_POOP_COOLDOWN;
    private float hydration = MAX_HYDRATION;      // an adult's water: it needs it to poop properly
    private boolean danced;                       // the young have done the poo poo dance for the poop they need to do
    private float soloDanceRoll = this.random.nextFloat(); // below SOLO_DANCE_CHANCE, an ako can dance without a parent
    private int zeroEasySeconds;
    private float dirt;                           // 0 (clean) to 100 (filthy)
    private float tongueSpoilage;                 // 0 (tough) to 100 (spoiled): sweets spoil it, bitter food toughens it

    // The nest assigned to this Yukkuri (shared with one partner of a different type), or null. Saved.
    @Nullable
    private BlockPos nestPos;

    // The nest a baby was born at, where its parents keep the stash. Babies don't count as residents.
    @Nullable
    private BlockPos homeNestPos;

    // The ground this Yukkuri knows: waypoints it has walked between, and the areas it has been to.
    // Both are shared with its mate and learned from its parents. Saved with the entity.
    private final WaypointMap waypoints = new WaypointMap();
    @Nullable
    private WaypointMap.Node lastWaypoint;
    @Nullable
    private BlockPos previousWaypointSample;                  // where it was at the last waypoint update
    private final ExploredMap explored = new ExploredMap();

    // The route it's following right now: a chain of waypoints to a destination
    private final List<BlockPos> route = new ArrayList<>();
    @Nullable
    private BlockPos routeTarget;
    private int routeUsedTick;                                // the last tick a goal walked along the route
    private int nextRoutePlanTick;
    @Nullable
    private WaypointMap.Node lastRouteEnd;                     // the waypoint the current route finishes at
    private final Map<WaypointMap.Node, Integer> rejectedEnds = new HashMap<>(); // finishing waypoints that led nowhere -> until tick
    @Nullable
    private BlockPos lastReachedWaypoint;                      // the last waypoint of the route it got to
    @Nullable
    private BlockPos watchedWaypoint;                          // the waypoint it is heading for, watched for headway
    private double watchBest;                                  // the closest it has got to it
    private int watchTick;                                     // when it last got closer
    // Waypoints that are close by but not really the same place (across a wall), and until when to ignore them
    private final Map<WaypointMap.Node, Integer> rejectedWaypoints = new HashMap<>();

    // Places food was found (by this Yukkuri or its mate). Saved with the entity.
    private final List<FoodSite> foodSites = new ArrayList<>();
    private int lastFoodEventTick = -1000000;
    @Nullable
    private FoodSite tripInvitation;   // a hunting ground its partner invited it to (see inviteMateTo)
    private int tripInvitationUntil;

    // Pregnancy. Saved with the entity.
    // Who feeds the little ones at this nest (see updateFeeding). Babies can't eat the stash while a parent lives.
    public enum FeedRole { NONE, KEEPER, PERIODIC }

    private FeedRole feedRole = FeedRole.NONE;
    // Settled at birth, for good: 3 in 4 Yukkuri are born hunters. If its parents die and it is hungry, a hunter
    // leaves the nest to forage (even a newborn); the rest stay and live off the stash.
    private boolean bornHunter;
    private boolean orphaned;                 // a baby whose parents have all died: it eats the stash itself
    private boolean pregnant;
    private int gestationTicks;
    private int litterSize;
    private static final float EYE_MUTATION_CHANCE = 0.05f;
    @Nullable
    private YukkuriType pregnancyPartnerType; // the other parent's type, for the babies
    @Nullable
    private EyeSet pregnancyPartnerEyes;      // the other parent's eyes, for the babies
    @Nullable
    private Lineage pregnancyPartnerLineage;  // the other parent's paste lineage, for the babies
    @Nullable
    private UUID pregnancyPartnerId;
    @Nullable
    private Lineage lineage;                  // the stats it inherited (see getLineage). Saved.
    private float growthHeldBack;             // growth owed back to a slow-growing baby (see aiStep)
    private int traceTicks;                   // while above 0, a gohei shows this Yukkuri's paths (see traceParticles)
    private long homeBlockedSince = -1;       // game time it first couldn't find a way home (-1 = it can)
    private long homeBlockedLast = -1;        // game time of its latest failed attempt
    private final Map<BlockPos, Long> abandonedNests = new HashMap<>(); // nest -> game time it's forgotten
    private int postpartumTicks;
    private long litterId;                    // babies born together share this (the game time of the birth)

    private UUID companionId;               // the adult of a different type it has paired up with, even before it has a nest. Saved.
    private boolean wife;                   // took the wife's role when it first got pregnant: keeps house and has the litters
    private boolean husband;                // lives with a wife, and does the hunting
    private boolean hasPartnerAtNest = true; // another adult lives at its nest (worked out every nest check)
    private boolean slowedByPregnancy;       // what its speed was last set for
    private int digFatigue;     // blocks dug since it last got hungrier for it
    private int lastCarryTick;   // when it last picked something up
    @Nullable
    private Stage appliedStage;  // the stage its speed and health were last set for
    private int stashCheckTick = -STASH_CHECK_INTERVAL; // when stashNeedsFood was last worked out
    @Nullable
    private BlockPos stashCheckNest;
    private boolean stashCheckResult;

    // The client doesn't know a mob's exact age, so the server sends this flag for rendering
    private static final EntityDataAccessor<Boolean> NEWBORN =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.BOOLEAN);

    // Which kind of Yukkuri this is (Marisa, Reimu, ...), synced so the client can draw its hair
    private static final EntityDataAccessor<Integer> TYPE =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.INT);

    // Which eye look this Yukkuri has, synced so the client can draw it
    private static final EntityDataAccessor<Integer> EYES =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.INT);

    // How easy it is taking it (0 to 100) and where that is heading, synced for the gohei and for looks
    private static final EntityDataAccessor<Integer> EASY =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EASY_TARGET =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.INT);

    // Whether it is squatting to poop, for the animation: 0 no, 1 normally, 2 upset (played faster)
    private static final EntityDataAccessor<Integer> POOP_POSE =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.INT);
    public static final int POSE_NONE = 0;
    public static final int POSE_POOP = 1;
    public static final int POSE_POOP_QUICK = 2;
    public static final int POSE_DANCE = 3;        // the poo poo dance
    public static final int POSE_DANCE_QUICK = 4;

    // Dirtiness, 0 (clean) to 100 (filthy). Synced so the client can show it (and, one day, draw it).
    private static final EntityDataAccessor<Integer> DIRT =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.INT);

    // Anti-easiness syndrome: easy hit zero, and it can't do anything until it has recovered
    private static final EntityDataAccessor<Boolean> ANTI_EASY =
            SynchedEntityData.defineId(YukkuriEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public YukkuriEntity(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        // Above 1.0 = always drops on death, whatever killed it, and never damaged
        this.bornHunter = this.random.nextInt(HUNTER_ODDS + 1) < HUNTER_ODDS; // babies are made by this constructor too
        this.setDropChance(EquipmentSlot.HEAD, 2.0f);
        // Food it's carrying also always drops if it dies
        this.setDropChance(EquipmentSlot.MAINHAND, 2.0f);
        // Water hurts them, so route planning treats it as something to go around
        this.setPathfindingMalus(PathType.WATER, 16.0f);
        this.setPathfindingMalus(PathType.WATER_BORDER, 8.0f);
    }

    public YukkuriType getYukkuriType() {
        return YukkuriType.byId(this.entityData.get(TYPE));
    }

    public void setYukkuriType(YukkuriType type) {
        this.entityData.set(TYPE, type.ordinal());
    }

    public EyeSet getEyeSet() {
        return EyeSet.byId(this.entityData.get(EYES));
    }

    public void setEyeSet(EyeSet eyes) {
        this.entityData.set(EYES, eyes.ordinal());
    }

    // True only for Ze Hat (used for rain protection)
    public boolean isWearingHat() {
        return this.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ZEHAT);
    }

    // Gives the Yukkuri its own type's accessory, if that type has one
    private void putOnAccessory() {
        Item accessory = this.getYukkuriType().getAccessory();
        if (accessory != null) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(accessory));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("YukkuriType", this.getYukkuriType().getName());
        tag.putString("EyeSet", this.getEyeSet().getName());
        tag.put("Lineage", this.getLineage().save());
        tag.putInt("Hunger", this.hunger);
        tag.put("Easy", this.easyMeter.save());
        tag.putFloat("TongueSpoilage", this.tongueSpoilage);
        tag.putFloat("Bowel", this.bowel);
        tag.putFloat("Hydration", this.hydration);
        tag.putFloat("Dirt", this.dirt);
        tag.putBoolean("Danced", this.danced);
        tag.putBoolean("AntiEasy", this.isAntiEasy());
        tag.putInt("ZeroEasySeconds", this.zeroEasySeconds);
        tag.putBoolean("Hunter", this.bornHunter);
        tag.putBoolean("Wife", this.wife);
        if (this.companionId != null) {
            tag.putUUID("Companion", this.companionId);
        }
        putPos(tag, "Nest", this.nestPos);
        putPos(tag, "Home", this.homeNestPos);
        if (!this.waypoints.isEmpty()) {
            tag.putLongArray("WaypointPos", this.waypoints.savePositions());
            tag.putIntArray("WaypointLinks", this.waypoints.saveLinks());
        }
        if (this.explored.size() > 0) {
            tag.putLongArray("ExploredKeys", this.explored.saveKeys());
            tag.putLongArray("ExploredTimes", this.explored.saveTimes());
        }
        tag.putLongArray("ForsakenKeys", this.explored.saveForsaken());
        tag.putLongArray("StrikeKeys", this.explored.saveStrikeKeys());
        tag.putIntArray("StrikeCounts", this.explored.saveStrikeCounts());
        if (this.explored.blockedCount() > 0) {
            tag.putLongArray("BlockedKeys", this.explored.saveBlockedKeys());
            tag.putLongArray("BlockedTimes", this.explored.saveBlockedTimes());
        }
        tag.putLongArray("DeadEnds", this.waypoints.saveDeadEnds());
        if (!this.foodSites.isEmpty()) {
            ListTag sites = new ListTag();
            for (FoodSite site : this.foodSites) {
                sites.add(site.save());
            }
            tag.put("FoodSites", sites);
        }
        if (this.pregnant) {
            tag.putBoolean("Pregnant", true);
            tag.putInt("Gestation", this.gestationTicks);
            tag.putInt("LitterSize", this.litterSize);
            if (this.pregnancyPartnerType != null) {
                tag.putString("PartnerType", this.pregnancyPartnerType.getName());
            }
            if (this.pregnancyPartnerEyes != null) {
                tag.putString("PartnerEyes", this.pregnancyPartnerEyes.getName());
            }
        }
        tag.putInt("Postpartum", this.postpartumTicks);
        tag.putLong("Litter", this.litterId);
    }

    private static void putPos(CompoundTag tag, String prefix, @Nullable BlockPos pos) {
        if (pos != null) {
            tag.putInt(prefix + "X", pos.getX());
            tag.putInt(prefix + "Y", pos.getY());
            tag.putInt(prefix + "Z", pos.getZ());
        }
    }

    @Nullable
    private static BlockPos getPos(CompoundTag tag, String prefix) {
        return tag.contains(prefix + "X")
                ? new BlockPos(tag.getInt(prefix + "X"), tag.getInt(prefix + "Y"), tag.getInt(prefix + "Z")) : null;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("YukkuriType")) {
            this.setYukkuriType(YukkuriType.byName(tag.getString("YukkuriType")));
        }
        if (tag.contains("EyeSet")) {
            this.setEyeSet(EyeSet.byName(tag.getString("EyeSet")));
        }
        // An older Yukkuri with no saved lineage is given one the first time it is needed (see getLineage)
        this.lineage = tag.contains("Lineage")
                ? Lineage.load(tag.getCompound("Lineage"), this.getYukkuriType()) : null;
        this.nestPos = getPos(tag, "Nest");
        this.homeNestPos = getPos(tag, "Home");
        this.waypoints.load(tag.getLongArray("WaypointPos"), tag.getIntArray("WaypointLinks"),
                this.level().getGameTime());
        this.lastWaypoint = null;
        this.waypoints.loadDeadEnds(tag.getLongArray("DeadEnds"));
        this.explored.load(tag.getLongArray("ExploredKeys"), tag.getLongArray("ExploredTimes"));
        this.explored.loadBlocked(tag.getLongArray("BlockedKeys"), tag.getLongArray("BlockedTimes"));
        this.explored.loadStrikes(tag.getLongArray("ForsakenKeys"), tag.getLongArray("StrikeKeys"),
                tag.getIntArray("StrikeCounts"));
        this.foodSites.clear();
        ListTag sites = tag.getList("FoodSites", Tag.TAG_COMPOUND);
        for (int i = 0; i < sites.size(); i++) {
            this.foodSites.add(FoodSite.load(sites.getCompound(i)));
        }
        for (FoodSite site : this.foodSites) {
            WaypointMap.Node node = this.waypoints.nearest(site.pos, 1.0);
            if (node != null) {
                node.anchor = true; // a hunting ground is a waypoint
            }
        }
        this.pregnant = tag.getBoolean("Pregnant");
        this.gestationTicks = tag.getInt("Gestation");
        this.litterSize = tag.getInt("LitterSize");
        this.pregnancyPartnerType = tag.contains("PartnerType")
                ? YukkuriType.byName(tag.getString("PartnerType")) : null;
        this.pregnancyPartnerEyes = tag.contains("PartnerEyes")
                ? EyeSet.byName(tag.getString("PartnerEyes")) : null;
        this.pregnancyPartnerLineage = tag.contains("PartnerLineage")
                ? Lineage.load(tag.getCompound("PartnerLineage"),
                this.pregnancyPartnerType != null ? this.pregnancyPartnerType : this.getYukkuriType()) : null;
        this.pregnancyPartnerId = tag.hasUUID("PartnerId") ? tag.getUUID("PartnerId") : null;
        this.postpartumTicks = tag.getInt("Postpartum");
        this.litterId = tag.getLong("Litter");
        this.wife = tag.getBoolean("Wife");
        this.companionId = tag.hasUUID("Companion") ? tag.getUUID("Companion") : null;
        if (tag.contains("Hunter")) {
            this.bornHunter = tag.getBoolean("Hunter"); // older saves keep the roll made when they were loaded
        }
        if (tag.contains("Hunger")) {
            this.hunger = Math.clamp(tag.getInt("Hunger"), 0, MAX_HUNGER);
        }
        this.bowel = Math.clamp(tag.getFloat("Bowel"), 0.0f, MAX_BOWEL);
        if (tag.contains("Hydration")) {
            this.hydration = Math.clamp(tag.getFloat("Hydration"), 0.0f, MAX_HYDRATION);
        }
        this.danced = tag.getBoolean("Danced");
        this.dirt = Math.clamp(tag.getFloat("Dirt"), 0.0f, MAX_DIRT);
        this.entityData.set(DIRT, Math.round(this.dirt));
        this.entityData.set(ANTI_EASY, tag.getBoolean("AntiEasy"));
        this.zeroEasySeconds = tag.getInt("ZeroEasySeconds");
        if (tag.contains("TongueSpoilage")) {
            this.tongueSpoilage = Math.clamp(tag.getFloat("TongueSpoilage"), 0.0f, Taste.MAX_SPOILAGE);
        }
        if (tag.contains("Easy")) {
            this.easyMeter.load(tag.getCompound("Easy")); // an older one without it settles on its first update
            this.syncEasy();
        }
    }

    // Runs for spawn eggs, /summon and natural spawns
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, groupData);
        this.setYukkuriType(YukkuriType.random(level.getRandom()));
        this.setEyeSet(EyeSet.random(level.getRandom()));
        this.lineage = Lineage.founder(this.getYukkuriType(), level.getRandom());
        this.putOnAccessory();
        return data;
    }

    // ---- Test hooks (the gohei's test buttons use these, see GoheiTests) ----

    public int uneasyMemoryCount() {
        return this.easyMeter.uneasyCount();
    }

    public void setHungerForTest(int value) {
        this.hunger = Math.clamp(value, 0, MAX_HUNGER);
    }

    public void setTongueSpoilage(float value) {
        this.tongueSpoilage = Math.clamp(value, 0.0f, Taste.MAX_SPOILAGE);
    }

    // Starts its inherited stats over, as if it were a new wild one of its kind
    public void rerollLineage() {
        this.lineage = Lineage.founder(this.getYukkuriType(), this.random);
    }

    // ---- Easy ----

    // The room around its home (its easy place), worked out at most every five seconds because it looks at a dozen
    // blocks. Null if it has no home.
    @Nullable
    public EasyPlace getHomePlace() {
        BlockPos home = this.getHomePos();
        if (home == null || !(this.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        if (this.homePlace == null || !home.equals(this.homePlaceFor)
                || this.tickCount - this.homePlaceTick >= HOME_PLACE_CACHE_TICKS) {
            this.homePlace = EasyPlace.find(serverLevel, home);
            this.homePlaceFor = home.immutable();
            this.homePlaceTick = this.tickCount;
        }
        return this.homePlace;
    }

    // How full its stomach is, 0 to 1
    public float getFullness() {
        return (float) this.hunger / MAX_HUNGER;
    }

    // How easy it is taking it, 0 to 100 (the client has it too)
    public int getEasy() {
        return this.entityData.get(EASY);
    }

    // Where its easy is heading
    public int getEasyTarget() {
        return this.entityData.get(EASY_TARGET);
    }

    // Starts a timed modifier on its easy target (see EasyModifiers). Server only.
    @SuppressWarnings("unused") // used by the features that build on the easy meter
    public void addEasyModifier(EasyModifiers.Def modifier) {
        this.addEasyModifier(modifier, 1.0f);
    }

    public void addEasyModifier(EasyModifiers.Def modifier, float strength) {
        this.easyMeter.apply(modifier, strength);
        this.syncEasy();
    }

    // A shock: easy changes at once by this much (negative to hurt it), and the lingering modifier, if any, stays
    // in the target for a while
    public void shockEasy(float amount, @Nullable EasyModifiers.Def lingering) {
        this.easyMeter.shock(amount, lingering);
        this.syncEasy();
    }

    // Forgets its uneasy memories (what pooping will do). Returns how many.
    public int clearUneasyMemories() {
        return this.easyMeter.clearUneasy();
    }

    private void syncEasy() {
        this.entityData.set(EASY, Math.round(this.easyMeter.easy()));
        this.entityData.set(EASY_TARGET, Math.round(this.easyMeter.target()));
    }

    // Being attacked by something (not starving, not the rain, not a fall) is a shock
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide() && source.getEntity() != null) {
            this.shockEasy(-15.0f, EasyModifiers.ATTACKED);
        }
        return hurt;
    }

    private static int easyLevel(int easy) {
        return easy <= 25 ? GoheiReport.BAD : easy <= 40 ? GoheiReport.WARN : easy >= 70 ? GoheiReport.GOOD
                : GoheiReport.NORMAL;
    }

    // The Easy tab: how it is doing, where it is heading and what is making it up
    private void addEasyLines(GoheiReport.Builder b, Player player) {
        int easy = this.getEasy();
        int target = this.getEasyTarget();
        // Only the low-easy lines are marked as warnings, since the compact view shows every warning. The Easy bar
        // itself isn't one: the Status tab's (compact) bar is the one that gets the colour, so it isn't shown twice.
        boolean low = easy <= 40;
        b.add("Easy", easy + "/100").bar(easy);
        b.add("Heading to", target + (target > easy ? " (rising)" : target < easy ? " (falling)" : " (steady)"));
        EasyMeter.Term worst = this.easyMeter.worstTerm();
        if (worst != null) {
            Entry pulling = b.add("Pulling it down", worst.label());
            if (low) {
                pulling.warn();
            }
        }
        b.add("Baseline", String.valueOf(Math.round(this.getStat(LineageStats.EASY_BASELINE))));
        b.add("Comfort eats below", String.valueOf(Math.round(this.getStat(LineageStats.OVEREATING_THRESHOLD))));
        if (this.canOvereat()) {
            b.add("Wants comfort food", "yes").warn();
        }
        for (EasyMeter.Term term : this.easyMeter.terms()) {
            int points = Math.round(term.points());
            b.add(term.label(), (points > 0 ? "+" : "") + points).level(
                    points > 0 ? GoheiReport.GOOD : low && points < 0 ? GoheiReport.WARN : GoheiReport.NORMAL);
        }
        int uneasy = this.easyMeter.uneasyCount();
        if (uneasy > 0) {
            b.add("Uneasy memories", uneasy + " (weight " + Math.round(this.easyMeter.uneasyWeight()) + ", it poops at "
                    + Math.round(STRESS_POOP_WEIGHT) + ")");
        }
    }

    // ---- Species and lineage ----

    // Its inherited stats. A Yukkuri that has none yet (one saved before lineages existed, or made some other way)
    // becomes a founder of its species the first time they are asked for.
    public Lineage getLineage() {
        if (this.lineage == null) {
            this.lineage = Lineage.founder(this.getYukkuriType(), this.random);
        }
        return this.lineage;
    }

    // One inherited stat: yukkuri.getStat(LineageStats.TRUST). See LineageStats for the list and how to add one.
    public float getStat(LineageStat stat) {
        return this.getLineage().get(stat);
    }

    // What it leaves behind when it dies depends on its type (see YukkuriType.rollDrops)
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);
        for (ItemStack drop : this.getYukkuriType().rollDrops(this.random)) {
            this.spawnAtLocation(drop);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, Stage.ADULT.health)
                .add(Attributes.MOVEMENT_SPEED, Stage.ADULT.speed)
                .add(Attributes.FOLLOW_RANGE, PATHFINDING_RANGE)
                .add(Attributes.SAFE_FALL_DISTANCE, Stage.ADULT.safeFall);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(NEWBORN, false);
        builder.define(TYPE, YukkuriType.MARISA.ordinal());
        builder.define(EYES, EyeSet.BASIC_EYES.ordinal());
        builder.define(EASY, 50);
        builder.define(EASY_TARGET, 50);
        builder.define(POOP_POSE, POSE_NONE);
        builder.define(ANTI_EASY, false);
        builder.define(DIRT, 0);
    }

    public boolean isNewborn() {
        return this.entityData.get(NEWBORN);
    }

    // Resize the hitbox when the stage changes
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (NEWBORN.equals(key)) {
            this.refreshDimensions();
        }
        super.onSyncedDataUpdated(key);
    }

    @Override
    public float getAgeScale() {
        return this.isNewborn() ? NEWBORN_HITBOX_SCALE : super.getAgeScale();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SeekShelterFromRainGoal(this, 1.25));
        this.goalSelector.addGoal(1, new LeaveWaterGoal(this, 1.4));
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(2, new FeedYoungGoal(this, 1.0));
        this.goalSelector.addGoal(3, new GoToNestGoal(this, 1.0));
        this.goalSelector.addGoal(3, new GoHomeGoal(this, 1.0));
        this.goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(4, new EatDroppedFoodGoal(this, 1.1)); // food, and sweets (even when full)
        this.goalSelector.addGoal(4, new EatStashGoal(this, 1.0));
        this.goalSelector.addGoal(4, new AvoidPoopGoal(this, 1.2));   // keeps away from bean paste lying about
        this.goalSelector.addGoal(2, new PoopGoal(this, 1.0, true));  // after something upsetting: at once, right here
        this.goalSelector.addGoal(5, new PoopGoal(this, 1.0));        // after eating: when it needs to, away from home
        this.goalSelector.addGoal(5, new DrinkWaterGoal(this, 1.0));  // an adult needs water to poop properly
        this.goalSelector.addGoal(5, new EatBlocksGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new StoreFoodGoal(this, 1.0));
        this.goalSelector.addGoal(5, new TemptGoal(this, 1.1, this::isFood, false));
        this.goalSelector.addGoal(6, new CollectFoodGoal(this, 1.0));
        this.goalSelector.addGoal(6, new EatBlocksGoal(this, 1.0, true));
        this.goalSelector.addGoal(6, new BuildNestGoal(this, 1.0));
        this.goalSelector.addGoal(6, new FollowCompanionGoal(this, 1.0));
        this.goalSelector.addGoal(6, new DisperseGoal(this, 1.0));
        // Set off for a remembered food site. Low priority, so any food found on the way takes over.
        this.goalSelector.addGoal(7, new RevisitFoodGoal(this, 1.0));
        this.goalSelector.addGoal(7, new ExploreForFoodGoal(this, 1.0));
        // Don't wander while it's raining, or at night when it has a nest to be in. Wandering also
        // respects the leash set in updateRestriction(), so it stays near home.
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !YukkuriEntity.this.shouldStayHome() && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0f));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    public void aiStep() {
        // Vanilla ages a baby by 1 every tick. To slow that down, now and then hold the age back by 1 first
        // so that tick's growth cancels out.
        if (!this.level().isClientSide() && this.getAge() < 0) {
            this.growthHeldBack += 1.0f - this.getGrowthRate();
            if (this.growthHeldBack >= 1.0f) {
                this.growthHeldBack -= 1.0f;
                this.setAge(this.getAge() - 1);
            }
        }
        super.aiStep();

        // Keep the newborn flag in step with the real age (server only; it syncs to clients)
        if (!this.level().isClientSide()) {
            boolean newborn = this.getAge() < NEWBORN_AGE_THRESHOLD;
            if (newborn != this.isNewborn()) {
                this.entityData.set(NEWBORN, newborn);
            }
            this.updateStageAttributes();
            if (this.tickCount % PATHING_CHECK_INTERVAL == 0) {
                this.updatePathingRange();
            }
            int hungerTicks = this.isBaby() ? BABY_HUNGER_DECAY_TICKS : ADULT_HUNGER_DECAY_TICKS;
            if (this.pregnant) {
                hungerTicks /= PREGNANT_HUNGER_FACTOR;
            }
            if (this.tickCount % hungerTicks == 0 && this.hunger > 0) {
                this.hunger--;
            }
            if (this.hunger <= 0 && this.tickCount % STARVE_DAMAGE_INTERVAL == 0) {
                this.hurt(this.damageSources().starve(), STARVE_DAMAGE); // starving kills
            }
            this.tickPregnancy();
            if (this.tickCount % EasyMeter.UPDATE_TICKS == 0) {
                this.easyMeter.tick(this);
                this.syncEasy();
                this.hydration = Math.max(0.0f, this.hydration - HYDRATION_LOSS);
                this.updateAntiEasy();
                this.tickDirt();
            }
            if (!this.route.isEmpty() && this.tickCount - this.routeUsedTick > ROUTE_STALE_TICKS) {
                this.route.clear(); // no goal is following it any more (it found food, or turned to something else)
                this.routeTarget = null;
            }
            if (this.traceTicks > 0) {
                this.traceTicks--;
                if (this.tickCount % TRACE_INTERVAL == 0) {
                    this.traceParticles();
                }
            }
            if (this.tickCount % EAT_CARRIED_INTERVAL == 0 && !this.isAntiEasy()) {
                this.eatCarriedIfHungry();
            }
            if (this.tickCount % NEST_CHECK_INTERVAL == 0) {
                this.validateNest();
                this.updateRestriction();
                this.shareFoodWithMate();
                this.learnFoodFromParents();
            }
            if (this.tickCount % WAYPOINT_INTERVAL == 0) {
                this.updateWaypoints();
            }
            if ((this.tickCount + this.getId()) % MEMORY_TIDY_INTERVAL == 0) {
                this.tidyMapMemory();
            }
            if (this.tickCount % EXPLORE_CHECK_INTERVAL == 0 && !this.staysNearNest()) {
                this.explored.markVisited(this.blockPosition(), this.level().getGameTime());
            }
            if (this.tickCount % AUTO_BREED_INTERVAL == 0 && !this.isAntiEasy()) {
                this.tryAutoBreed();
            }
        }

        // isInRain() is only true where rain is actually falling on this spot (open sky, rainy biome)
        if (!this.level().isClientSide()
                && this.tickCount % RAIN_DAMAGE_INTERVAL == 0
                && this.isInRain()) {
            if (this.isWearingHat()) {
                // Only Ze Hat shields from rain: it loses durability instead of the Yukkuri taking damage
                this.getItemBySlot(EquipmentSlot.HEAD).hurtAndBreak(1, this, EquipmentSlot.HEAD);
            } else {
                this.hurt(this.damageSources().drown(), RAIN_DAMAGE);
            }
        }

        // Standing or swimming in water hurts, and a hat doesn't help
        if (!this.level().isClientSide()
                && this.tickCount % WATER_DAMAGE_INTERVAL == 0
                && this.isInWater()) {
            this.hurt(this.damageSources().drown(), WATER_DAMAGE);
        }
    }

    private Stage getStage() {
        return this.isNewborn() ? Stage.NEWBORN : this.isBaby() ? Stage.BABY : Stage.ADULT;
    }

    // Speed and health follow the life stage. Only touched when the stage changes.
    private void updateStageAttributes() {
        Stage stage = this.getStage();
        if (stage == this.appliedStage && this.pregnant == this.slowedByPregnancy) {
            return;
        }
        boolean newStage = stage != this.appliedStage;
        this.appliedStage = stage;
        this.slowedByPregnancy = this.pregnant;
        double speed = this.pregnant ? stage.speed * PREGNANT_SPEED_FACTOR : stage.speed;
        AttributeInstance movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null && movement.getBaseValue() != speed) {
            movement.setBaseValue(speed);
        }
        if (!newStage) {
            return;
        }
        AttributeInstance safeFall = this.getAttribute(Attributes.SAFE_FALL_DISTANCE);
        if (safeFall != null && safeFall.getBaseValue() != stage.safeFall) {
            safeFall.setBaseValue(stage.safeFall);
        }
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != stage.health) {
            // Keep the same fraction of health, so growing up doesn't look like an injury
            float fraction = this.getHealth() / this.getMaxHealth();
            health.setBaseValue(stage.health);
            this.setHealth(fraction * this.getMaxHealth());
        }
    }

    // Its path-finding reaches 48 blocks in the rain and 16 otherwise
    private void updatePathingRange() {
        AttributeInstance range = this.getAttribute(Attributes.FOLLOW_RANGE);
        double wanted = this.isRainyWeather() ? RAIN_PATHFINDING_RANGE : PATHFINDING_RANGE;
        if (range != null && range.getBaseValue() != wanted) {
            range.setBaseValue(wanted);
        }
    }

    // The path-finder gets enough nodes to search the full rain range, not just the 16-block range it was made with
    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                return super.createPathFinder(Math.max(maxVisitedNodes, (int) (RAIN_PATHFINDING_RANGE * 16.0)));
            }

            // Babies can't jump, so a route that climbs onto a block isn't a route for them: it is as good as no path
            @Override
            protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy,
                                      float followRange) {
                Path path = super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
                return path != null && YukkuriEntity.this.isBaby() && climbs(path) ? null : path;
            }
        };
    }

    // Does the path step up onto a higher block anywhere?
    private static boolean climbs(Path path) {
        for (int i = 1; i < path.getNodeCount(); i++) {
            if (path.getNode(i).y > path.getNode(i - 1).y) {
                return true;
            }
        }
        return false;
    }

    // Babies can't jump up onto blocks (they still step up a carpet or slab)
    @Override
    public void jumpFromGround() {
        if (!this.isBaby()) {
            super.jumpFromGround();
        }
    }

    // ---- The gohei: details and path particles ----

    private static final int TRACE_TICKS = 1200;      // a trace lasts a minute
    private static final int TRACE_INTERVAL = 4;      // and redraws five times a second, so it never flickers
    private static final double TRACE_VIEW_RANGE = 64.0;
    private static final int TRACE_PARTICLE_BUDGET = 500; // most particles drawn per redraw
    private static final DustParticleOptions ROUTE_DUST = new DustParticleOptions(new Vector3f(1.0f, 0.1f, 0.1f), 1.8f);
    private static final DustParticleOptions MAP_DUST = new DustParticleOptions(new Vector3f(0.2f, 0.55f, 1.0f), 1.3f);
    private static final DustParticleOptions DEAD_END_DUST = new DustParticleOptions(new Vector3f(1.0f, 0.6f, 0.0f), 3.0f);
    private static final DustParticleOptions NODE_DUST = new DustParticleOptions(new Vector3f(0.6f, 0.85f, 1.0f), 2.6f);

    // Shift-clicking with the gohei: just the path display, no window
    public void togglePaths(Player player) {
        this.togglePaths();
        player.displayClientMessage(Component.literal(this.traceTicks > 0
                ? "Showing its paths while you hold the gohei (shift-click again to hide)"
                : "Path display off"), true);
    }

    private void togglePaths() {
        this.traceTicks = this.traceTicks > 0 ? 0 : TRACE_TICKS;
    }

    // Called when a player right-clicks this Yukkuri with a gohei: opens a window of what it knows, and turns the
    // path display on (or off if it was already on)
    public void inspect(Player player) {
        this.togglePaths();
        this.sendReport(player);
    }

    public void sendReport(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            GoheiReportPayload.send(serverPlayer, this.buildReport(player));
        }
    }

    private static int hungerLevel(int hunger) {
        return hunger <= HUNGER_BAD ? GoheiReport.BAD : hunger <= HUNGER_WARN ? GoheiReport.WARN : GoheiReport.NORMAL;
    }

    // The gohei's report: what each section (see GoheiSections) has to say about this Yukkuri. The compact view
    // shows the lines marked compact, and anything that is a warning or a problem.
    private GoheiReport buildReport(Player player) {
        GoheiReport.Builder b = GoheiReport.builder(capitalize(this.getYukkuriType().getName()) + " "
                + this.getStage().label + ", " + this.getEyeSet().getName(), this.getId(), GoheiItem.themeOf(player).id());
        GoheiSections.build(this, b, player);
        for (GoheiButtons.Button button : GoheiButtons.visibleFor(this, player)) {
            b.button(button.id(), button.label(), button.tooltip(), button.tab());
        }
        return b.build();
    }

    // Registers what the gohei shows of a Yukkuri and of a nest. Called once at startup (see GoheiItem).
    public static void registerGoheiSections() {
        GoheiSections.register("Status", 100, YukkuriEntity::addStatusLines);
        GoheiSections.register("Easy", 150, YukkuriEntity::addEasyLines);
        GoheiSections.register("Family", 200, YukkuriEntity::addFamilyLines);
        GoheiSections.register("Nest", 300, YukkuriEntity::addOwnNestLines);
        GoheiSections.register("Food", 400, YukkuriEntity::addFoodLines);
        GoheiSections.register("Food", 450, YukkuriEntity::addTasteLines);
        GoheiSections.register("Map", 500, YukkuriEntity::addMapLines);
        GoheiSections.register("Lineage", 600, YukkuriEntity::addLineageLines);
        GoheiSections.registerNest("Nest", 100, (level, nest, b, viewer) -> addNestLines(b, level, nest, viewer));
        GoheiSections.registerNest("Easy place", 200, (level, nest, b, viewer) -> {
            for (String line : EasyPlace.find(level, nest).explain(level)) {
                b.parse(line);
            }
        });
    }

    private void addStatusLines(GoheiReport.Builder b, Player player) {
        Level level = this.level();
        b.add("Hunger", this.hunger + "/" + MAX_HUNGER).bar(this.hunger * 100 / MAX_HUNGER)
                .level(hungerLevel(this.hunger)).compact();
        b.add("Easy", this.getEasy() + "/100").bar(this.getEasy()).level(easyLevel(this.getEasy())).compact();
        int dirtiness = this.getDirt();
        Entry dirtLine = b.add("Dirt", dirtiness + "/100").bar(dirtiness)
                .level(dirtiness >= FILTHY ? GoheiReport.WARN : GoheiReport.NORMAL);
        if (dirtiness >= 20) {
            dirtLine.compact(); // only worth the compact view once it shows
        }
        if (this.isAntiEasy()) {
            b.add("Condition", "anti-easiness syndrome: it can't do anything until it is easier").bad().compact();
        } else if (this.isNewborn() && this.getEasy() <= 0) {
            b.add("Condition", "pooping itself to death").bad().compact();
        }
        if (this.isBaby()) {
            // Shown against the best pace for its stage, so a full baby reads 100%
            int pace = Math.round(this.getGrowthRate() / this.bestGrowthRate() * 100);
            b.add("Growing at", pace + "% pace").bar(pace).level(pace < 50 ? GoheiReport.WARN : GoheiReport.NORMAL)
                    .compact();
        }
        if (this.pregnant) {
            int seconds = Math.max(0, this.gestationTicks) / 20;
            boolean alone = this.nestPos != null && !this.hasPartnerAtNest;
            Entry pregnancy = b.add("Pregnant", this.litterSize + " expected, due in about " + seconds + "s"
                    + (alone ? ", no partner left, so it hunts for itself, slowly" : "")).compact();
            if (alone) {
                pregnancy.warn();
            }
        } else if (this.postpartumTicks > 0) {
            b.add("Recovering", "from giving birth").compact();
        }
        if (this.homeBlockedSince >= 0) {
            b.add("Home", "can't find a way there").bad().compact();
        }
        b.add("Doing", this.describeGoals()
                + (this.route.isEmpty() || this.routeTarget == null ? "" : ", following a route to "
                + describePos(this.routeTarget, player))).compact();
        if (!this.getMainHandItem().isEmpty()) {
            b.add("Carrying", this.getMainHandItem().getCount() + " " + this.getMainHandItem().getHoverName().getString());
        }
        if (level.isRaining()) {
            b.add("Rain", this.rainStatus()).level(this.isInRain() && !this.isWearingHat() ? GoheiReport.BAD
                    : GoheiReport.NORMAL).compact();
        }
        b.add("Path display", this.traceTicks > 0 ? "on while you hold the gohei" : "off").good();
    }

    private void addFamilyLines(GoheiReport.Builder b, Player player) {
        Level level = this.level();
        YukkuriEntity companion = this.getCompanion();
        if (companion != null) {
            b.add("Paired with", "a " + companion.getYukkuriType().getName() + (this.nestPos == null
                    ? ", and they have no nest yet" + (this.waitsForCompanionToBuild()
                    ? ": it stays with its mate, who builds it" : ": it builds the nest") : "")).at(companion.blockPosition())
                    .compact();
        }
        if (this.wife) {
            b.add("Role", "wife, she has the litters and stays home to look after the little ones").compact();
        } else if (this.husband) {
            b.add("Role", "husband, he hunts while his wife looks after the little ones").compact();
        }
        b.add("Breeding", this.breedingStatus()).level(this.breedingStatus().equals("ready") ? GoheiReport.GOOD
                : GoheiReport.NORMAL).compact();
        if (this.isBaby() && this.homeNestPos != null) {
            if (this.orphaned) {
                b.add("Fed by", "nobody, its parents are gone, so it munch-munches the stash itself").warn();
            } else {
                b.add("Fed by", "its parents (it can't munch-munch the stash itself)");
            }
        } else if (this.feedRole == FeedRole.KEEPER) {
            b.add("Feeding the little ones", "keeping house, staying home to feed them");
        } else if (this.feedRole == FeedRole.PERIODIC) {
            b.add("Feeding the little ones", "coming back to feed them");
        }
        if (this.homeNestPos != null) {
            b.add("Birth nest", describePos(this.homeNestPos, player) + ", " + describeYoung(level, this.homeNestPos))
                    .at(this.homeNestPos);
        }
    }

    private void addOwnNestLines(GoheiReport.Builder b, Player player) {
        Level level = this.level();
        if (this.nestPos != null) {
            addNestLines(b, level, this.nestPos, player);
        } else {
            b.add("Nest", "none (" + this.whyNoNest() + ")").warn().compact();
        }
    }

    // Its tongue, and what it likes and dislikes (kinds it is lukewarm about aren't listed)
    private void addTasteLines(GoheiReport.Builder b, Player player) {
        int spoilage = Math.round(this.tongueSpoilage);
        b.add("Tongue", Taste.describe(this.tongueSpoilage) + " (" + spoilage + "/100)").bar(spoilage)
                .level(spoilage >= 70 ? GoheiReport.WARN : GoheiReport.NORMAL);
        int urge = Math.round(this.getBowelUrge() * 100);
        b.add("Bowel", this.isConstipated() ? "constipated: " + this.whyConstipated()
                        : this.isDesperateToPoop() ? "can't hold it" : this.needsToPoop() ? "needs to poop" : "fine")
                .bar(Math.min(100, urge * 2 / 3))
                .level(this.isDesperateToPoop() || this.isConstipated() ? GoheiReport.WARN : GoheiReport.NORMAL);
        if (!this.isBaby()) {
            int water = Math.round(this.hydration);
            b.add("Water", water + "/100" + (this.hydration < POOP_HYDRATION ? " (too dry to poop)" : ""))
                    .bar(water).level(this.hydration < POOP_HYDRATION ? GoheiReport.WARN : GoheiReport.NORMAL);
        }
        List<String> likes = new ArrayList<>();
        List<String> dislikes = new ArrayList<>();
        sortTaste(LineageStats.LIKES_SWEET, "sweets", likes, dislikes);
        for (Flavor flavor : Flavor.values()) {
            sortTaste(flavor.preference(), flavor.label(), likes, dislikes);
        }
        b.add("Human food", "loves it, more than natural food (not bitter or salty ones)");
        b.add("Likes", likes.isEmpty() ? "nothing in particular" : String.join(", ", likes));
        b.add("Dislikes", dislikes.isEmpty() ? "nothing in particular" : String.join(", ", dislikes));
    }

    private void sortTaste(LineageStat stat, String name, List<String> likes, List<String> dislikes) {
        float liking = this.getStat(stat);
        if (liking >= 0.3f) {
            likes.add(name);
        } else if (liking <= -0.3f) {
            dislikes.add(name);
        }
    }

    private void addFoodLines(GoheiReport.Builder b, Player player) {
        Level level = this.level();
        b.add("Foraging", this.foragingStatus()).compact();
        long now = level.getGameTime();
        b.add("Remembers", this.foodSites.size() + " Mr. Hunting Ground(s)");
        int shown = 0;
        for (FoodSite site : this.foodSites) {
            if (shown++ >= MAX_GROUNDS_SHOWN) {
                break;
            }
            String amount = site.isSurveyed() ? site.abundance().label() : "not sure how much";
            boolean resting = now < site.depletedUntil || (site.isSurveyed()
                    && site.abundance().ordinal() <= Abundance.SOME.ordinal() && now - site.surveyed < SOME_RETURN_WAIT_TICKS);
            boolean unreachable = now < site.unreachableUntil;
            String note = unreachable ? " (couldn't get there last time, will try again soon)"
                    : resting ? " (waiting for it to sprout up, easy!)" : "";
            Entry ground = b.add("Mr. Hunting Ground", describePos(site.pos, player) + ": " + amount + note).at(site.pos);
            if (unreachable) {
                ground.warn();
            }
        }
    }

    // The Lineage tab: what it is, where it comes from and every inherited stat (a new stat in LineageStats shows
    // here by itself)
    private void addLineageLines(GoheiReport.Builder b, Player player) {
        Lineage lineage = this.getLineage();
        YukkuriType type = this.getYukkuriType();
        b.add("Species", capitalize(type.getName()) + (type.parent() != null
                ? ", a subspecies of " + capitalize(type.parent().getName()) : ""));
        StringBuilder mix = new StringBuilder();
        lineage.ancestry().entrySet().stream().sorted((x, y) -> Float.compare(y.getValue(), x.getValue()))
                .forEach(entry -> mix.append(mix.isEmpty() ? "" : ", ").append(capitalize(entry.getKey().getName()))
                        .append(" ").append(Math.round(entry.getValue() * 100)).append("%"));
        b.add("Paste from", mix.toString());
        b.add("Generation", lineage.generation() == 0 ? "founder (born in the wild)" : String.valueOf(lineage.generation()));
        for (LineageStat stat : LineageStats.all()) {
            float value = lineage.get(stat);
            b.add(stat.name(), stat.describe(value)).bar(Math.round(stat.fraction(value) * 100));
        }
    }

    private void addMapLines(GoheiReport.Builder b, Player player) {
        long now = this.level().getGameTime();
        b.add("Waypoints", this.waypoints.size() + " (" + this.waypoints.countDeadEnds(now, DEAD_END_EXPIRY)
                + " of them dead ends)");
        b.add("Can't get to", this.explored.blockedCount() + " area(s)");
        Entry forsaken = b.add("Given up on", this.explored.forsakenCount() + " area(s) for good");
        if (this.explored.forsakenCount() > 0) {
            forsaken.warn();
        }
        if (!this.route.isEmpty() && this.routeTarget != null) {
            b.add("Following a route to", describePos(this.routeTarget, player)).at(this.routeTarget);
        }
    }

    // Who lives at a nest and how it is doing: the Nest tab (and the nest report). The first lines are the summary.
    private static void addNestLines(GoheiReport.Builder b, Level level, BlockPos nest, Player viewer) {
        b.add("Nest", describePos(nest, viewer)).at(nest).compact();
        EasyPlace place = EasyPlace.find(level, nest);
        b.add("Easy place", place.describe() + ", quality " + place.score());
        List<YukkuriEntity> adults = getNestOccupants(level, nest);
        b.add("Living there", describeFamily(level, nest)).compact();
        int litters = countLitters(level, nest);
        b.add("Litters", litters + " of " + MAX_LITTERS).level(litters >= MAX_LITTERS ? GoheiReport.WARN
                : GoheiReport.NORMAL);
        for (YukkuriEntity adult : adults) {
            String role = adult.wife ? ", wife" : adult.husband ? ", husband" : "";
            b.add(capitalize(adult.getYukkuriType().getName()), adult.getStage().label + role + ", hunger "
                    + adult.hunger + "/" + MAX_HUNGER).bar(adult.hunger * 100 / MAX_HUNGER)
                    .level(hungerLevel(adult.hunger)).at(adult.blockPosition());
        }
        int have = stashFoodPoints(level, nest);
        int need = dailyFoodNeed(level, nest);
        b.add("Stash", countStash(level, nest) + " items, munch-munch for " + have + " of the " + need
                        + " needed for a day").bar(need <= 0 ? 100 : have * 100 / need)
                .level(have < need / 2 ? GoheiReport.WARN : GoheiReport.NORMAL).compact();
        if (level instanceof ServerLevel serverLevel) {
            Map<String, Integer> totals = new LinkedHashMap<>();
            for (ItemStack stack : NestStash.get(serverLevel).snapshot(nest)) {
                totals.merge(stack.getHoverName().getString(), stack.getCount(), Integer::sum);
            }
            if (totals.isEmpty()) {
                b.add("In the stash", "nothing").warn();
            }
            totals.forEach((name, count) -> b.add(name, "x" + count));
        }
    }

    // The report for a nest (sneak + right-click it with the gohei): who lives there, and why its easy place
    // scores what it does
    public static GoheiReport nestReport(ServerLevel level, BlockPos nest, Player viewer) {
        GoheiReport.Builder b = GoheiReport.builder("Nest at " + nest.getX() + " " + nest.getY() + " " + nest.getZ(), -1,
                GoheiItem.themeOf(viewer).id());
        GoheiSections.buildNest(level, nest, b, viewer);
        return b.build();
    }

    // For the gohei, while it rains: is it getting wet, and can it run home?
    private String rainStatus() {
        StringBuilder text = new StringBuilder(this.isInRain() ? "rain is falling on it" : "it is under cover");
        if (this.isWearingHat()) {
            text.append(" (its hat keeps the rain off)");
        }
        BlockPos home = this.getHomePos();
        if (home == null) {
            return text.append("; no home to run to, so it looks for a covered spot nearby").toString();
        }
        double distance = Math.sqrt(this.distanceToSqr(Vec3.atBottomCenterOf(home)));
        text.append("; home is ").append(Math.round(distance)).append(" blocks away and ")
                .append(isRainingAt(this.level(), home) ? "the rain reaches it" : "covered");
        if (distance > 32.0) {
            text.append(", too far to run to, so it looks for a covered spot nearby");
        }
        return text.toString();
    }

    // The most likely reason this Yukkuri has no nest yet, for the gohei readout
    private String whyNoNest() {
        if (this.isBaby()) {
            return "still a baby: only adults settle";
        }
        if (this.isAbandonedAnything()) {
            return "it recently abandoned a nest it couldn't reach";
        }
        if (this.homeNestPos != null && this.homeNestPos.distSqr(this.blockPosition()) < DISPERSAL_DISTANCE * DISPERSAL_DISTANCE) {
            return "must settle at least " + (int) DISPERSAL_DISTANCE + " blocks from its birth nest, now "
                    + Math.round(Math.sqrt(this.homeNestPos.distSqr(this.blockPosition()))) + " away";
        }
        if (!this.canGrief()) {
            return "mobGriefing is off, so it can't dig or build a nest";
        }
        if (this.hunger < BUILD_MIN_HUNGER) {
            return "too hungry to build: hunger " + this.hunger + ", needs " + BUILD_MIN_HUNGER;
        }
        if (this.isRainyWeather()) {
            return "waiting out the rain";
        }
        if (this.bestBurrowScore() < 0) {
            return "no dirt hillside here to dig a burrow into, and no free covered spot nearby";
        }
        return "a place to dig exists nearby; it checks every few seconds";
    }

    // Names of the AI goals running right now, e.g. "RevisitFood, Munch-munch DroppedFood": what it's up to. Shown by the gohei, which says "munch-munch" for eating.
    private String describeGoals() {
        List<String> names = new ArrayList<>();
        for (WrappedGoal wrapped : this.goalSelector.getAvailableGoals()) {
            if (wrapped.isRunning()) {
                Class<?> type = wrapped.getGoal().getClass();
                String name = type.getSimpleName().isEmpty() ? type.getSuperclass().getSimpleName() : type.getSimpleName();
                names.add(wrapped.getGoal() instanceof EatDroppedFoodGoal eating && eating.isAfterSweets()
                        ? "Sweet-sweet"
                        : name.replace("Goal", "").replaceFirst("^Eat", "Munch-munch "));
            }
        }
        return names.isEmpty() ? "idle" : String.join(", ", names);
    }

    private boolean isAbandonedAnything() {
        return !this.abandonedNests.isEmpty();
    }

    // The living babies born at this nest
    private static List<YukkuriEntity> livingYoung(Level level, BlockPos nest) {
        return level.getEntitiesOfClass(YukkuriEntity.class, new AABB(nest).inflate(NEST_LOOKUP_RADIUS),
                y -> y.isAlive() && y.isBaby() && nest.equals(y.homeNestPos));
    }

    // How many litters this nest has going: groups of living babies born together, plus one for a pregnancy
    public static int countLitters(Level level, BlockPos nest) {
        Set<Long> litters = new HashSet<>();
        for (YukkuriEntity baby : livingYoung(level, nest)) {
            litters.add(baby.litterId);
        }
        int count = litters.size();
        for (YukkuriEntity parent : getNestOccupants(level, nest)) {
            if (parent.pregnant) {
                count++;
            }
        }
        return count;
    }

    // Does anyone (an adult, or a baby born there) still live at this nest?
    public static boolean isInhabited(Level level, BlockPos nest) {
        return !getNestOccupants(level, nest).isEmpty() || !livingYoung(level, nest).isEmpty();
    }

    // A nest raises at most MAX_LITTERS litters at once. True if this Yukkuri's nest has room for another.
    private boolean nestHasRoomForLitter() {
        return this.nestPos == null || countLitters(this.level(), this.nestPos) < MAX_LITTERS;
    }

    // "3 babies (1 newborn)": the living babies born at this nest. Babies are counted against the nest they
    // were born at, and stop counting once they've grown up and settled elsewhere.
    private static String describeYoung(Level level, BlockPos nest) {
        List<YukkuriEntity> young = livingYoung(level, nest);
        long newborns = young.stream().filter(YukkuriEntity::isNewborn).count();
        String text = young.size() + (young.size() == 1 ? " baby" : " babies");
        text = newborns > 0 ? text + " (" + newborns + " newborn)" : text;
        long litters = young.stream().map(y -> y.litterId).distinct().count();
        return litters > 1 ? text + " in " + litters + " litters" : text;
    }

    // "2 adults, 3 babies (1 newborn) in 2 litters": who lives at this nest
    public static String describeFamily(Level level, BlockPos nest) {
        int adults = getNestOccupants(level, nest).size();
        return adults + (adults == 1 ? " adult, " : " adults, ") + describeYoung(level, nest);
    }

    // ---- Feeding the little ones ----

    // Babies can't eat the stash while a parent lives (they have to be fed), and a hungry baby needs food from
    // someone. Runs every couple of seconds:
    //  - a baby works out whether it's an orphan (no adult lives at its birth nest);
    //  - an adult works out its feeding role. If the nest has two parents, one of them (the keeper) stays home to
    //    feed the babies while the other forages. The keeper is the one who's pregnant, else the lowest id, and
    //    never one who's starving. With one parent, it comes back to feed them whenever a baby gets hungry.
    //    Nobody keeps house when there's nothing in the stash to feed them with: then everyone goes foraging.
    private void updateFeeding(Level level) {
        this.feedRole = FeedRole.NONE;
        if (this.isBaby()) {
            this.orphaned = this.homeNestPos != null && getNestOccupants(level, this.homeNestPos).isEmpty();
            return;
        }
        if (this.nestPos == null || this.hunger <= STARVING_HUNGER) {
            return;
        }
        List<YukkuriEntity> young = livingYoung(level, this.nestPos);
        if (young.stream().noneMatch(y -> y.hunger < FULL_HUNGER) || !this.hasFoodForYoung()) {
            return;
        }
        List<YukkuriEntity> parents = getNestOccupants(level, this.nestPos);
        if (parents.size() >= 2) {
            YukkuriEntity keeper = null;
            for (YukkuriEntity parent : parents) {
                if (parent.hunger <= STARVING_HUNGER) {
                    continue;
                }
                if (keeper == null || parent.isBetterKeeperThan(keeper)) {
                    keeper = parent;
                }
            }
            if (keeper == this) {
                this.feedRole = FeedRole.KEEPER;
            }
        } else if (young.stream().anyMatch(y -> y.hunger <= PERIODIC_FEED_HUNGER)) {
            this.feedRole = FeedRole.PERIODIC;
        }
    }

    // An orphan born a hunter (see bornHunter) that is hungry enough to go out after food
    @SuppressWarnings("BooleanMethodIsAlwaysInverted") // callers all ask "is it not hunting?"
    public boolean isHuntingOrphan() {
        return this.bornHunter && this.orphaned && this.isBaby() && this.hunger <= TRIP_HUNGER;
    }

    // Newborns are kept within a few blocks of the nest and don't map the ground, unless they are orphans out hunting
    private boolean staysNearNest() {
        return this.isNewborn() && !this.isHuntingOrphan();
    }

    // Babies stay put while grown-ups look for food, unless they are orphans out hunting
    public boolean cannotForage() {
        return this.isBaby() && !this.isHuntingOrphan();
    }

    // The wife keeps house; failing her (she is starving, or gone), a pregnant one, then the lower id
    private boolean isBetterKeeperThan(YukkuriEntity other) {
        if (this.wife != other.wife) {
            return this.wife;
        }
        if (this.pregnant != other.pregnant) {
            return this.pregnant;
        }
        return this.getUUID().compareTo(other.getUUID()) < 0;
    }

    public FeedRole getFeedRole() {
        return this.feedRole;
    }

    // Is there anything in this nest's stash a baby could eat?
    public boolean hasFoodForYoung() {
        return this.nestPos != null && this.level() instanceof ServerLevel level
                && NestStash.get(level).hasEatable(this.nestPos, s -> hungerValue(s) > 0);
    }

    public boolean isHungryYoung(YukkuriEntity baby) {
        return baby.hunger < FULL_HUNGER;
    }

    // The hungriest baby born at this nest that isn't full yet
    @Nullable
    public YukkuriEntity pickHungryYoung() {
        if (this.nestPos == null) {
            return null;
        }
        YukkuriEntity hungriest = null;
        for (YukkuriEntity baby : livingYoung(this.level(), this.nestPos)) {
            if (this.isHungryYoung(baby) && (hungriest == null || baby.hunger < hungriest.hunger)) {
                hungriest = baby;
            }
        }
        return hungriest;
    }

    // Takes one item out of the stash and feeds it to this baby (sweets first, they're for the little ones).
    // Returns what it fed (empty if the stash had nothing it could eat).
    public ItemStack feedYoung(YukkuriEntity baby) {
        if (this.nestPos == null || !(this.level() instanceof ServerLevel level)) {
            return ItemStack.EMPTY;
        }
        ItemStack food = NestStash.get(level).takeOne(this.nestPos, baby::canEat, s -> s.is(SWEETS));
        if (!food.isEmpty()) {
            baby.eat(food);
        }
        return food;
    }

    // What it's doing about food, or why it isn't going for any: the same checks the food goals make
    private String foragingStatus() {
        if (this.isBaby() && !this.isHuntingOrphan()) {
            return this.orphaned && !this.bornHunter
                    ? "an orphan that wasn't born a hunter, so it stays and lives off the stash" : "babies don't forage";
        }
        if (this.getHomePos() == null) {
            return "no nest to come back to, so it doesn't set off";
        }
        if (this.shouldStayHome()) {
            return this.isRainyWeather() ? "staying in because it's raining"
                    : "staying home (night, pregnant, or keeping house for the little ones)";
        }
        if (!this.needsFood()) {
            return "doesn't need food right now (hunger " + this.hunger + ")";
        }
        if (!this.foodSites.isEmpty() && this.pickFoodSite() != null) {
            return "heading for a Mr. Hunting Ground";
        }
        String why = this.foodSites.isEmpty() ? "no Mr. Hunting Grounds known"
                : "waiting for its Mr. Hunting Grounds to sprout up, easy! (they are empty, or nearly)";
        if (!this.canGrief()) {
            return why + ", and it won't explore with mobGriefing off";
        }
        return this.pickExploreTarget() == null
                ? why + ", and nowhere is left to explore (everything in range is explored or blocked off; it tries again as the memory wears off)"
                : why + ", so it will explore somewhere new";
    }

    // Why it can't breed right now, or "ready"
    private String breedingStatus() {
        if (this.isBaby()) {
            return "too young";
        }
        if (this.isInLove()) {
            return "courting";
        }
        List<String> blockers = new ArrayList<>();
        if (this.pregnant) {
            blockers.add("carrying a litter");
        }
        if (this.getAge() > 0) {
            blockers.add("resting after mating (" + this.getAge() / 20 + "s)");
        }
        if (!this.isFull()) {
            blockers.add("not full enough (hunger " + this.hunger + ", needs " + FULL_HUNGER + ")");
        }
        if (this.nestPos == null) {
            blockers.add("no nest");
        } else {
            if (!this.hasNestPartner()) {
                blockers.add("no partner of a different type at its nest");
            }
            if (!this.nestHasRoomForLitter()) {
                blockers.add("its nest has too many little ones to raise");
            }
        }
        return blockers.isEmpty() ? "ready" : String.join("; ", blockers);
    }

    // Clears everything it has learned about the world: hunting grounds, waypoints, explored areas, nests it gave
    // up on and the route it was following. It starts finding its way around again from scratch.
    public void forgetMemory(Player player) {
        say(player, capitalize(this.getYukkuriType().getName()) + " forgot "
                + this.foodSites.size() + " Mr. Hunting Ground(s), " + this.waypoints.size() + " waypoint(s), "
                + this.explored.size() + " explored area(s) and " + this.abandonedNests.size()
                + " abandoned nest(s)");
        this.foodSites.clear();
        this.waypoints.clear();
        this.rejectedEnds.clear();
        this.lastRouteEnd = null;
        this.explored.clear();
        this.abandonedNests.clear();
        this.lastWaypoint = null;
        this.lastReachedWaypoint = null;
        this.route.clear();
        this.routeTarget = null;
        this.homeBlockedSince = -1;
        this.getNavigation().stop();
        this.playSound(ModSounds.GOHEI_FORGET, 1.0f, 1.0f);
    }

    private static void say(Player player, String text) {
        player.sendSystemMessage(Component.literal(text));
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String describePos(BlockPos pos, Player player) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ() + " ("
                + Math.round(Math.sqrt(player.distanceToSqr(Vec3.atCenterOf(pos)))) + " blocks away)";
    }

    // Draws, for every nearby player holding a gohei: the nest (white column) and its easy place (orange sparks), birth nest (blue flames),
    // remembered Mr. Hunting Grounds (green sparkles), the waypoint map (blue dots and lines) and the route it is
    // following right now (red line from the Yukkuri onwards).
    private void traceParticles() {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        // Each player holding a gohei sees what that gohei is set to show (sneak + right-click in the air cycles it)
        List<ServerPlayer> routeViewers = viewersOf(level, TraceMode::showsRoute);
        List<ServerPlayer> homeViewers = viewersOf(level, TraceMode::showsHomes);
        List<ServerPlayer> siteViewers = viewersOf(level, TraceMode::showsHuntingGrounds);
        List<ServerPlayer> mapViewers = viewersOf(level, TraceMode::showsWaypoints);
        List<ServerPlayer> deadEndViewers = viewersOf(level, TraceMode::showsDeadEnds);

        int[] budget = {TRACE_PARTICLE_BUDGET};
        if (!routeViewers.isEmpty()) {
            Vec3 previous = this.position().add(0, 0.2, 0);
            for (BlockPos step : this.route) {
                Vec3 next = Vec3.atBottomCenterOf(step).add(0, 0.2, 0);
                traceLine(level, routeViewers, ROUTE_DUST, previous, next, 0.3, budget);
                previous = next;
            }
        }
        if (!homeViewers.isEmpty()) {
            if (this.nestPos != null) {
                for (BlockPos cell : EasyPlace.find(level, this.nestPos).cells()) { // the easy place around it
                    traceDot(level, homeViewers, ParticleTypes.WAX_ON, Vec3.atCenterOf(cell), budget);
                }
                for (int i = 0; i < 12; i++) { // a tall beam you can spot from far away
                    traceDot(level, homeViewers, ParticleTypes.END_ROD, Vec3.atCenterOf(this.nestPos).add(0, 0.35 * i, 0), budget);
                }
            }
            if (this.homeNestPos != null) {
                for (int i = 0; i < 10; i++) {
                    traceDot(level, homeViewers, ParticleTypes.SOUL_FIRE_FLAME,
                            Vec3.atCenterOf(this.homeNestPos).add(0, 0.35 * i, 0), budget);
                }
            }
        }
        if (!siteViewers.isEmpty()) {
            for (FoodSite site : this.foodSites) {
                for (int i = 0; i < 4; i++) {
                    traceDot(level, siteViewers, ParticleTypes.HAPPY_VILLAGER, Vec3.atCenterOf(site.pos).add(0, 0.4 * i, 0), budget);
                }
            }
        }
        if (!mapViewers.isEmpty() || !deadEndViewers.isEmpty()) {
            for (WaypointMap.Node node : this.waypoints.getNodes()) {
                Vec3 from = Vec3.atBottomCenterOf(node.pos).add(0, 0.2, 0);
                if (node.isDeadEnd(level.getGameTime(), DEAD_END_EXPIRY)) { // orange: it got nowhere exploring on from here
                    for (int i = 0; i < 3; i++) {
                        traceDot(level, deadEndViewers, DEAD_END_DUST, from.add(0, 0.3 + 0.4 * i, 0), budget);
                    }
                } else if (!mapViewers.isEmpty()) {
                    traceDot(level, mapViewers, NODE_DUST, from.add(0, 0.3, 0), budget);
                }
                for (WaypointMap.Node other : mapViewers.isEmpty() ? List.<WaypointMap.Node>of() : node.links) {
                    if (System.identityHashCode(node) < System.identityHashCode(other)) { // each link once
                        traceLine(level, mapViewers, MAP_DUST, from, Vec3.atBottomCenterOf(other.pos).add(0, 0.2, 0), 0.75, budget);
                    }
                }
            }
        }
    }

    // The players in range holding a gohei whose mode shows this kind of thing
    private List<ServerPlayer> viewersOf(ServerLevel level, Predicate<TraceMode> shows) {
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            TraceMode mode = GoheiItem.modeOf(player);
            if (mode != null && shows.test(mode) && player.distanceToSqr(this) <= TRACE_VIEW_RANGE * TRACE_VIEW_RANGE) {
                viewers.add(player);
            }
        }
        return viewers;
    }

    private static void traceDot(ServerLevel level, List<ServerPlayer> viewers, ParticleOptions particle,
                                 Vec3 at, int[] budget) {
        if (budget[0]-- <= 0) {
            return;
        }
        for (ServerPlayer viewer : viewers) {
            level.sendParticles(viewer, particle, true, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    // A dotted line, one dot every `spacing` blocks
    private static void traceLine(ServerLevel level, List<ServerPlayer> viewers, ParticleOptions particle,
                                  Vec3 from, Vec3 to, double spacing, int[] budget) {
        double length = from.distanceTo(to);
        int dots = Math.max(1, (int) (length / spacing));
        for (int i = 1; i < dots && budget[0] > 0; i++) {
            traceDot(level, viewers, particle, from.lerp(to, (double) i / dots), budget);
        }
    }

    public int getHunger() {
        return this.hunger;
    }

    // The best pace for the stage this baby is in: the age ticks the stage spans, over the world ticks it should take
    private float bestGrowthRate() {
        return this.isNewborn()
                ? (BABY_AGE_SPAN + NEWBORN_AGE_THRESHOLD) / (float) NEWBORN_BEST_TICKS
                : -NEWBORN_AGE_THRESHOLD / (float) ADOLESCENT_BEST_TICKS;
    }

    // How fast this baby is growing, as a fraction of vanilla's pace (0.1 = ten times as long)
    public float getGrowthRate() {
        float hungerFactor = this.hunger >= FULL_HUNGER ? 1.0f
                : STARVING_GROWTH_FACTOR + (1.0f - STARVING_GROWTH_FACTOR) * this.hunger / FULL_HUNGER;
        return this.bestGrowthRate() * hungerFactor;
    }

    public boolean isHungry() {
        return this.hunger < MAX_HUNGER;
    }

    // How many hunger points an item restores (see YukkuriFoods for what each food is worth)
    public static int hungerValue(ItemStack stack) {
        return YukkuriFoods.of(stack).hunger();
    }

    // ---- Pooping ----

    public boolean needsToPoop() {
        return this.bowel >= POOP_THRESHOLD;
    }

    public boolean isDesperateToPoop() {
        return this.bowel >= POOP_THRESHOLD * DESPERATE_FACTOR;
    }

    // ---- Pooping properly ----

    // Can it poop properly right now? The young have to do the poo poo dance first: a ko can do it alone, an ako
    // only sometimes, and otherwise it needs a parent near. An adult must have drunk enough water.
    public boolean canPoopProperly() {
        if (!this.isBaby()) {
            return this.hydration >= POOP_HYDRATION;
        }
        return this.danced || this.isAdolescent() || this.soloDanceRoll < SOLO_DANCE_CHANCE || this.parentNear();
    }

    // It has to go and can't (it is dry, or it needs a parent to dance with): constipated
    public boolean isConstipated() {
        return this.needsToPoop() && !this.canPoopProperly();
    }

    public String whyConstipated() {
        return this.isBaby() ? "it needs a parent near to do the poo poo dance" : "it needs to drink water";
    }

    // The young have to dance first, until they have
    public boolean mustDance() {
        return this.isBaby() && !this.danced;
    }

    public void setDanced(boolean danced) {
        this.danced = danced;
    }

    // One of the adults of the nest it was born at is close by
    private boolean parentNear() {
        if (this.homeNestPos == null) {
            return false;
        }
        for (YukkuriEntity parent : getNestOccupants(this.level(), this.homeNestPos)) {
            if (!parent.isBaby() && parent.isAlive() && this.distanceToSqr(parent) <= PARENT_HELP_RADIUS_SQR) {
                return true;
            }
        }
        return false;
    }

    // ---- Water ----

    public float getHydration() {
        return this.hydration;
    }

    public boolean wantsWater() {
        return !this.isBaby() && this.hydration < THIRSTY_BELOW;
    }

    public void drink(float amount) {
        this.hydration = Math.min(MAX_HYDRATION, this.hydration + amount);
    }

    public void setHydrationForTest(float hydration) {
        this.hydration = Math.clamp(hydration, 0.0f, MAX_HYDRATION);
    }

    // ---- Dirtiness ----

    // 0 (clean) to 100 (filthy); the client has it too
    public int getDirt() {
        return this.entityData.get(DIRT);
    }

    public void makeDirty(float amount) {
        this.setDirt(this.dirt + amount);
    }

    // Lick-lick (and anything else that cleans) calls this
    @SuppressWarnings("unused") // used by the features that build on dirtiness
    public void clean(float amount) {
        this.setDirt(this.dirt - amount);
    }

    public void setDirt(float dirt) {
        this.dirt = Math.clamp(dirt, 0.0f, MAX_DIRT);
        this.entityData.set(DIRT, Math.round(this.dirt));
    }

    // Once a second: standing in bean paste or mud makes it dirtier. Otherwise, at home, a little wears off.
    private void tickDirt() {
        float gain = 0.0f;
        if (!this.level().getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(PASTE_TOUCH_RADIUS),
                item -> item.getItem().is(ModItems.BEAN_PASTE)).isEmpty()) {
            gain += DIRT_PER_PASTE_SECOND;
        }
        if (this.level().getBlockState(this.getOnPos()).is(Blocks.MUD)) {
            gain += DIRT_PER_MUD_SECOND;
        }
        BlockPos home = this.getHomePos();
        if (gain > 0.0f) {
            this.makeDirty(gain);
        } else if (this.dirt > 0.0f && home != null && home.distSqr(this.blockPosition()) <= 64.0) {
            this.clean(DIRT_AT_HOME_LOSS);
        }
    }

    // ---- Anti-easiness syndrome ----

    public boolean isAntiEasy() {
        return this.entityData.get(ANTI_EASY);
    }

    // Once a second. At zero easy an adult or ko comes down with it (and can do nothing until its easy is back above
    // RECOVER_EASY); an ako poops itself to death after a few seconds at zero.
    private void updateAntiEasy() {
        boolean zero = this.getEasy() <= 0;
        if (this.isNewborn()) {
            this.zeroEasySeconds = zero ? this.zeroEasySeconds + 1 : 0;
            if (zero) {
                this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1.0f, 1.2f);
                if (this.zeroEasySeconds >= AKO_DEATH_SECONDS) {
                    this.poopToDeath();
                }
            }
            return;
        }
        boolean sick = this.isAntiEasy();
        if (!sick && zero) {
            this.entityData.set(ANTI_EASY, true);
            // whatever it was in the middle of stops now (and none of its goals run while it is ill)
            for (WrappedGoal wrapped : this.goalSelector.getAvailableGoals()) {
                if (wrapped.isRunning()) {
                    wrapped.stop();
                }
            }
            this.getNavigation().stop();
        } else if (sick && this.getEasy() >= RECOVER_EASY) {
            this.entityData.set(ANTI_EASY, false);
        }
    }

    // Nothing runs while it is ill: it just stands there. (An immobile mob doesn't think or move at all.)
    @Override
    protected boolean isImmobile() {
        return this.isAntiEasy() || super.isImmobile();
    }

    // The ako's end: it can't stop, and there is nothing left of it but bean paste
    private void poopToDeath() {
        this.spawnAtLocation(new ItemStack(ModItems.BEAN_PASTE));
        this.hurt(this.damageSources().genericKill(), this.getMaxHealth() + 1.0f);
    }

    // Starts or ends the squat animation (POSE_NONE, POSE_POOP or POSE_POOP_QUICK). Server only.
    public void setPoopPose(int pose) {
        this.entityData.set(POOP_POSE, pose);
    }

    // Is it so uneasy that it will poop right now? Its uneasy memories are heavy enough, it has something in it to
    // poop, and it hasn't gone in the last minute (so frightening one over and over is no endless supply of bean paste).
    public boolean isStressedToPoop() {
        return this.easyMeter.uneasyWeight() >= STRESS_POOP_WEIGHT && this.bowel >= STRESS_POOP_MIN_BOWEL
                && this.tickCount - this.lastPoopTick >= STRESS_POOP_COOLDOWN;
    }

    // How badly: 0 when empty, 1 at the point it needs to go, 1.5 when it can't wait
    public float getBowelUrge() {
        return this.bowel / POOP_THRESHOLD;
    }

    // It poops. What comes out is bean paste (it is what they are made of), which it won't eat and which revolts it
    // to see. Afterwards it forgets its uneasy memories and feels better, the more it had been carrying around.
    public void poop() {
        this.poop(false);
    }

    // onTheSpot: an upset one that had no time to pick a place (it gets dirtier, and so does one that couldn't hold it)
    public void poop(boolean onTheSpot) {
        if (this.level().isClientSide()) {
            return;
        }
        this.makeDirty(DIRT_POOP + (this.isDesperateToPoop() ? DIRT_POOP_DESPERATE : 0.0f)
                + (onTheSpot ? DIRT_POOP_ON_THE_SPOT : 0.0f));
        ItemStack paste = new ItemStack(ModItems.BEAN_PASTE);
        this.spawnAtLocation(paste);
        this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 1.0f, 1.0f);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, paste),
                    this.getX(), this.getY() + 0.2, this.getZ(), 8, 0.15, 0.1, 0.15, 0.04);
        }
        this.bowel = Math.max(0.0f, this.bowel - POOP_THRESHOLD);
        this.lastPoopTick = this.tickCount;
        this.danced = false; // next time it has to dance again
        this.soloDanceRoll = this.random.nextFloat();
        int forgotten = this.clearUneasyMemories();
        // It enjoys it: easy jumps the moment it has gone, and stays up for a while
        this.shockEasy(POOP_RELIEF_SHOCK, null);
        this.addEasyModifier(EasyModifiers.RELIEF, 1.0f + 0.5f * Math.min(forgotten, 2));
    }

    public void setBowelForTest(float urge) {
        this.bowel = Math.clamp(urge * POOP_THRESHOLD, 0.0f, MAX_BOWEL);
    }

    // The tongue: 0 (tough) to 100 (spoiled). Sweets spoil it, bitter food toughens it back.
    public float getTongueSpoilage() {
        return this.tongueSpoilage;
    }

    // How easily it is won over by sweets: 1.0 for a tough tongue up to 1.5 for a spoiled one (the human-fear design
    // uses this to scale how much a sweet calms it)
    public float getTongueFactor() {
        return 1.0f + this.tongueSpoilage / (2.0f * Taste.MAX_SPOILAGE);
    }

    // Of these dropped items, the ones that taste best to it (within a small margin of the best). It goes for those
    // first, then takes the closest of them.
    public List<ItemEntity> tastiest(List<ItemEntity> items) {
        if (items.size() < 2) {
            return items;
        }
        float[] scores = new float[items.size()];
        float best = -Float.MAX_VALUE;
        for (int i = 0; i < scores.length; i++) {
            scores[i] = Taste.judge(this, YukkuriFoods.of(items.get(i).getItem()));
            best = Math.max(best, scores[i]);
        }
        List<ItemEntity> picks = new ArrayList<>();
        for (int i = 0; i < scores.length; i++) {
            if (scores[i] >= best - TASTE_TIE) {
                picks.add(items.get(i));
            }
        }
        return picks;
    }

    // Does it want food right now? Hungry, or (for an adult) so low on easy that it will eat anyway
    public boolean wantsFood() {
        return this.isHungry() || this.canOvereat();
    }

    // Comfort eating: a full adult whose easy has dropped below its lineage threshold eats anyway, just to feel better.
    // The food is mostly wasted (the stomach is already full), which is the trouble with it. A meal or a treat lifts
    // its easy for a while (EasyModifiers.ATE), and until that wears off it doesn't do it again.
    public boolean canOvereat() {
        return !this.isBaby() && this.hunger >= MAX_HUNGER
                && this.getEasy() < Math.round(this.getStat(LineageStats.OVEREATING_THRESHOLD))
                && !this.easyMeter.isRunning(EasyModifiers.ATE)
                && !this.easyMeter.isRunning(EasyModifiers.ATE_SWEET);
    }

    // Is there more in the stash than the household needs for the day? Only then does it comfort-eat from it.
    private boolean stashHasSurplus() {
        return this.nestPos != null && !this.stashNeedsFood();
    }

    public boolean canEat(ItemStack stack) {
        return this.wantsFood() && hungerValue(stack) > 0;
    }

    // Sweets aren't food to a Yukkuri, they are a craving: eaten any time, even when full (see EatDroppedFoodGoal)
    public boolean isSweet(ItemStack stack) {
        return stack.is(SWEETS) && hungerValue(stack) > 0;
    }

    // Hunger points from a block: crops give 2, other edible plants 1, anything else 0
    public static int blockHungerValue(BlockState state) {
        return YukkuriFoods.of(state).hunger();
    }

    public boolean canEatBlock(BlockState state) {
        return this.isHungry() && blockHungerValue(state) > 0;
    }

    // Eating from the ground: fills hunger and nudges a baby's growth along.
    // Deliberately no healing and no love mode, so breeding still needs hand-feeding.
    public void eat(ItemStack stack) {
        consume(YukkuriFoods.of(stack));
    }

    // Same, for a block the Yukkuri just broke and ate
    public void eatBlock(BlockState state, BlockPos pos) {
        if (isGrass(state)) {
            // Grass eaten where it grows is as soft or hard as the patch: soft is sweet, hard is bitter
            GrassQuality.Grade grade = GrassQuality.bite(this.level(), pos, this.random);
            consume(YukkuriFoods.of(new ItemStack(grade.item())));
            return;
        }
        consume(YukkuriFoods.of(state));
    }

    // Eating fills the stomach and lifts its easy: a bigger meal more, something sweet more still
    private void consume(FoodValue food) {
        this.hunger = Math.min(MAX_HUNGER, this.hunger + food.hunger());
        this.bowel = Math.min(MAX_BOWEL, this.bowel + food.hunger()); // all of it comes out in the end
        this.playSound(SoundEvents.GENERIC_EAT, 1.0f, 1.0f);
        float taste = Taste.judge(this, food); // judged by the tongue it has now, before this bite changes it
        this.tongueSpoilage = Math.clamp(this.tongueSpoilage + Taste.spoilageChange(food, this.isBaby()),
                0.0f, Taste.MAX_SPOILAGE);
        this.makeDirty(food.sweetness() * DIRT_PER_SWEETNESS);
        if (taste >= TASTE_NOTICED) {
            this.addEasyModifier(EasyModifiers.TASTY, Math.min(taste, MAX_TASTE_STRENGTH));
        } else if (taste <= -TASTE_NOTICED) {
            this.addEasyModifier(EasyModifiers.NASTY, Math.min(-taste, MAX_TASTE_STRENGTH));
        }
        if (food.sweetness() > 0) {
            this.addEasyModifier(EasyModifiers.ATE_SWEET, Math.clamp(food.sweetness() / 15.0f, 0.5f, 2.0f));
        } else {
            this.addEasyModifier(EasyModifiers.ATE, Math.clamp(food.hunger() / 3.0f, 0.5f, 2.0f));
        }
    }

    public boolean isFull() {
        return this.hunger >= FULL_HUNGER;
    }

    @Nullable
    public BlockPos getNestPos() {
        return this.nestPos;
    }

    public void setNestPos(@Nullable BlockPos pos) {
        this.nestPos = pos;
        if (pos != null) {
            this.homeNestPos = null; // it has a nest of its own now: the birth nest no longer matters
        }
    }

    public boolean hasNest() {
        return this.nestPos != null;
    }

    // ---- Abandoning a home it can't reach ----

    // Called each time it tries to get home: routeFound says whether it found any way there. If it keeps
    // failing for a full minute (it's walled in, the way is flooded or blocked), it gives the home up.
    public void noteHomeRoute(boolean routeFound) {
        if (routeFound) {
            this.homeBlockedSince = -1;
            return;
        }
        long now = this.level().getGameTime();
        if (this.homeBlockedSince < 0 || now - this.homeBlockedLast > HOME_FAIL_GAP_TICKS) {
            this.homeBlockedSince = now; // a new run of failures
        }
        this.homeBlockedLast = now;
        if (now - this.homeBlockedSince >= ABANDON_AFTER_TICKS) {
            this.abandonHome();
        }
    }

    // ---- Digging ----

    // Digging is hard work: every DIG_BLOCKS_PER_HUNGER blocks dug costs a point of hunger
    public void tireFromDigging() {
        if (++this.digFatigue >= DIG_BLOCKS_PER_HUNGER) {
            this.digFatigue = 0;
            this.hunger = Math.max(0, this.hunger - 1);
        }
        this.makeDirty(DIRT_PER_BLOCK_DUG);
    }

    // Gives up the nest (an adult) or birth nest (a baby) for good: it becomes free to settle or dig
    // somewhere else, and won't take the same nest back for a while.
    public void abandonHome() {
        this.homeBlockedSince = -1;
        long forgetAt = this.level().getGameTime() + ABANDONED_MEMORY_TICKS;
        if (this.isBaby()) {
            if (this.homeNestPos != null) {
                this.abandonedNests.put(this.homeNestPos.immutable(), forgetAt);
                this.homeNestPos = null;
            }
        } else if (this.nestPos != null) {
            this.abandonedNests.put(this.nestPos.immutable(), forgetAt);
            this.nestPos = null;
        }
        this.getNavigation().stop();
        this.playSound(SoundEvents.VILLAGER_NO, 0.6f, 1.4f);
    }

    // Is this a nest it gave up on recently?
    public boolean isAbandoned(BlockPos pos) {
        if (this.abandonedNests.isEmpty()) {
            return false;
        }
        long now = this.level().getGameTime();
        this.abandonedNests.values().removeIf(forgetAt -> forgetAt <= now);
        for (BlockPos gone : this.abandonedNests.keySet()) {
            if (gone.distSqr(pos) <= 4.0) {
                return true;
            }
        }
        return false;
    }


    private boolean isNearNest() {
        return this.nestPos != null
                && this.distanceToSqr(Vec3.atCenterOf(this.nestPos)) <= BREEDING_NEST_RADIUS * BREEDING_NEST_RADIUS;
    }

    // A nest is our nest block or any carpet (CarpetBlock covers every vanilla carpet), or a block in the tag
    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public static boolean isNestBlock(BlockState state) {
        return state.getBlock() instanceof CarpetBlock || state.is(NEST_BLOCKS);
    }

    // True when something solid is above this spot, so rain can't reach it
    public static boolean isRoofed(Level level, BlockPos pos) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1;
    }

    // Every living Yukkuri that has this block as its assigned nest
    public static List<YukkuriEntity> getNestOccupants(Level level, BlockPos nest) {
        return level.getEntitiesOfClass(YukkuriEntity.class, new AABB(nest).inflate(NEST_LOOKUP_RADIUS),
                y -> y.isAlive() && nest.equals(y.nestPos));
    }

    // True if no Yukkuri's nest is within NEST_MIN_SPACING blocks of this spot
    public boolean isNestSpotFree(Level level, BlockPos spot) {
        double minSqr = (double) NEST_MIN_SPACING * NEST_MIN_SPACING;
        return level.getEntitiesOfClass(YukkuriEntity.class, new AABB(spot).inflate(NEST_MIN_SPACING),
                y -> y != this && y.isAlive() && y.nestPos != null && y.nestPos.distSqr(spot) < minSqr).isEmpty();
    }

    // Does this Yukkuri share its nest with one of a different type?
    public boolean hasNestPartner() {
        if (this.nestPos == null) {
            return false;
        }
        for (YukkuriEntity other : getNestOccupants(this.level(), this.nestPos)) {
            if (other != this && other.getYukkuriType() != this.getYukkuriType()) {
                return true;
            }
        }
        return false;
    }

    // The adult it paired up with (in the wild, or at a nest), if it is loaded and still a valid mate
    @Nullable
    public YukkuriEntity getCompanion() {
        if (this.companionId == null || !(this.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        if (serverLevel.getEntity(this.companionId) instanceof YukkuriEntity other && other.isAlive() && !other.isBaby()
                && other.getYukkuriType() != this.getYukkuriType()
                && (other.companionId == null || other.companionId.equals(this.getUUID()))) {
            return other;
        }
        return null;
    }

    // Of a pair with no nest, the one with the lower id builds it, and the other waits with it
    public boolean waitsForCompanionToBuild() {
        YukkuriEntity companion = this.getCompanion();
        return companion != null && companion.nestPos == null && this.getUUID().compareTo(companion.getUUID()) > 0;
    }

    public boolean companionHasNest() {
        YukkuriEntity companion = this.getCompanion();
        return companion != null && companion.nestPos != null;
    }

    // Two adults of different types, both without a nest and without a mate, who meet in the wild pair up
    private void findCompanion() {
        if (this.isBaby() || this.getCompanion() != null) {
            return;
        }
        YukkuriEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (YukkuriEntity other : this.level().getEntitiesOfClass(YukkuriEntity.class,
                this.getBoundingBox().inflate(PAIR_RADIUS),
                y -> y != this && y.isAlive() && !y.isBaby() && y.nestPos == null && y.getCompanion() == null
                        && !y.pregnant && y.getYukkuriType() != this.getYukkuriType())) {
            double distance = this.distanceToSqr(other);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = other;
            }
        }
        if (best != null) {
            this.companionId = best.getUUID();
            best.companionId = this.getUUID();
        }
    }

    // Moves into its mate's nest once the mate has one (and nobody else lives there)
    private boolean joinCompanionNest() {
        YukkuriEntity companion = this.getCompanion();
        if (companion == null || companion.nestPos == null || this.isAbandoned(companion.nestPos)
                || getNestOccupants(this.level(), companion.nestPos).size() != 1) {
            return false;
        }
        this.setNestPos(companion.nestPos);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        YukkuriEntity companion = this.getCompanion();
        if (companion != null) {
            companion.companionId = null; // widowed: free to pair up again
            companion.shockEasy(-25.0f, EasyModifiers.LOST_MATE);
        }
        super.die(source);
    }

    // Gives an adult without a nest one, if it can find one without building:
    //  1. join a nest where a Yukkuri of a different type lives alone (this forms a pair), or
    //  2. adopt a roofed nest block or carpet nearby that nobody has claimed and isn't next to another nest.
    public boolean trySettle() {
        return this.trySettle(true);
    }

    // With weighDigging, a free nest is passed over if a burrow it could dig nearby would rate higher
    // (BuildNestGoal then digs it). BuildNestGoal calls this with false when it turns out it can't dig.
    public boolean trySettle(boolean weighDigging) {
        if (this.nestPos != null) {
            return true;
        }
        if (this.isBaby()) {
            return false;
        }
        if (this.joinCompanionNest()) {
            return true;
        }
        Level level = this.level();

        YukkuriEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (YukkuriEntity other : level.getEntitiesOfClass(YukkuriEntity.class,
                this.getBoundingBox().inflate(JOIN_SEARCH_RADIUS),
                y -> y != this && !y.isBaby() && y.nestPos != null
                        && y.getYukkuriType() != this.getYukkuriType()
                        && this.isFarEnoughFromNatal(y.nestPos)
                        && !this.isAbandoned(y.nestPos))) {
            double distance = this.distanceToSqr(other);
            if (distance < bestDistance && getNestOccupants(level, other.nestPos).size() == 1) {
                bestDistance = distance;
                best = other;
            }
        }
        if (best != null) {
            this.setNestPos(best.nestPos);
            return true;
        }

        BlockPos origin = this.blockPosition();
        BlockPos bestNest = null;
        int bestScore = -1;
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-NEST_SEARCH_RADIUS, -NEST_SEARCH_HEIGHT, -NEST_SEARCH_RADIUS),
                origin.offset(NEST_SEARCH_RADIUS, NEST_SEARCH_HEIGHT, NEST_SEARCH_RADIUS))) {
            // cheap checks first, the entity search in isNestSpotFree last
            if (!level.isLoaded(pos) || !isNestBlock(level.getBlockState(pos)) || !isRoofed(level, pos)
                    || !this.isFarEnoughFromNatal(pos) || this.isAbandoned(pos)) {
                continue;
            }
            // Prefer the best-built nest (walls, planks, a tunnel shape); distance only breaks ties
            int score = NestQuality.bestScore(level, pos);
            double distance = pos.distSqr(origin);
            boolean better = score > bestScore || (score == bestScore && distance < bestDistance);
            if (better && this.isNestSpotFree(level, pos)) {
                bestScore = score;
                bestDistance = distance;
                bestNest = pos.immutable(); // betweenClosed reuses one mutable position, so copy it
            }
        }
        if (bestNest != null) {
            if (weighDigging && this.canDigNow() && this.bestBurrowScore() > bestScore) {
                return false; // a burrow it could dig is better than this nest: let it dig
            }
            this.setNestPos(bestNest);
            return true;
        }
        return false;
    }

    // Is it able to dig a burrow right now (allowed to grief, and not too hungry)?
    private boolean canDigNow() {
        return this.hunger >= BUILD_MIN_HUNGER && this.canGrief();
    }

    // Same rule vanilla uses for creepers and endermen: the mobGriefing game rule switches off digging, building and
    // breaking plants. Every goal that does those asks this.
    public boolean canGrief() {
        return this.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    // The best score a dirt burrow (2x1, 1x3, 2x2 or 3x3) dug somewhere nearby would get, or -1 if there's nowhere
    // to dig one. Same sites BuildNestGoal considers; comparable with NestQuality.bestScore of an existing nest.
    private int bestBurrowScore() {
        Level level = this.level();
        BlockPos origin = this.blockPosition();
        int best = -1;
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-BURROW_SEARCH_RANGE, -BURROW_SEARCH_HEIGHT, -BURROW_SEARCH_RANGE),
                origin.offset(BURROW_SEARCH_RANGE, BURROW_SEARCH_HEIGHT, BURROW_SEARCH_RANGE))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || isRoofed(level, pos)
                    || !NestQuality.isSturdy(level, pos.below(), Direction.UP)
                    || !this.isFarEnoughFromNatal(pos)) {
                continue;
            }
            List<NestQuality.Burrow> burrows = new ArrayList<>();
            NestQuality.burrowsAt(level, pos, burrows);
            for (NestQuality.Burrow burrow : burrows) {
                if (burrow.score() > best && this.isNestSpotFree(level, burrow.nest())) {
                    best = burrow.score();
                }
            }
        }
        return best;
    }

    // Runs every couple of seconds: drop the nest if it's gone or uncovered, step aside if two of the
    // same type ended up in one nest, and look for a nest if there isn't one yet
    private void validateNest() {
        Level level = this.level();
        BlockPos home = this.isBaby() ? this.homeNestPos : this.nestPos;
        if (home != null && level instanceof ServerLevel serverLevel) {
            NestStash.get(serverLevel).markInhabited(home); // tells NestUpkeep someone still lives there
        }
        this.updateFeeding(level);
        List<YukkuriEntity> household = this.nestPos == null ? List.of() : getNestOccupants(level, this.nestPos);
        this.hasPartnerAtNest = household.size() > 1;
        this.husband = !this.wife && household.stream().anyMatch(other -> other != this && other.wife);
        if (this.nestPos == null) {
            if (!this.isBaby()) {
                this.findCompanion();
                this.trySettle();
            }
            return;
        }
        if (!this.isBaby() && this.homeNestPos != null) {
            this.homeNestPos = null; // an adult with a nest of its own no longer has a birth nest to avoid
        }
        if (!level.isLoaded(this.nestPos)) {
            return;
        }
        if (!isNestBlock(level.getBlockState(this.nestPos))) {
            // The nest block is gone: its stash falls out as ordinary items
            if (level instanceof ServerLevel serverLevel) {
                NestStash.get(serverLevel).spill(serverLevel, this.nestPos);
            }
            this.nestPos = null;
            return;
        }
        this.foodSites.removeIf(site -> this.isAtOwnHome(site.pos)); // forget any it noted down around home
        if (!isRoofed(level, this.nestPos)) {
            this.nestPos = null; // uncovered: it's no longer a home, but the stash stays for whoever moves in
            return;
        }
        for (YukkuriEntity other : getNestOccupants(level, this.nestPos)) {
            if (other != this && other.getYukkuriType() == this.getYukkuriType()
                    && other.getUUID().compareTo(this.getUUID()) < 0) {
                this.nestPos = null; // the one with the lower id keeps the nest
                return;
            }
        }
        if (this.tickCount % NEST_SWAP_CHECK_INTERVAL == 0) {
            this.considerMovingNests();
        }
    }

    // A lone adult that finds another lone adult of a different type living in a nest of its own: the two would
    // rather be a pair, so one moves in with the other and the old home is abandoned.
    //  - Neither has little ones: whoever has the worse nest moves into the better one (a tie: this one moves).
    //  - One has little ones: that parent leaves them, and moves into the nest of the one without.
    //  - Both have little ones: nobody leaves.
    // A pregnant Yukkuri never moves, since the litter is born at its nest.
    private void considerMovingNests() {
        Level level = this.level();
        BlockPos mine = this.nestPos;
        if (this.isBaby() || mine == null || this.pregnant || getNestOccupants(level, mine).size() != 1) {
            return;
        }
        List<YukkuriEntity> others = level.getEntitiesOfClass(YukkuriEntity.class,
                this.getBoundingBox().inflate(JOIN_SEARCH_RADIUS),
                y -> y != this && !y.isBaby() && y.nestPos != null && !y.nestPos.equals(mine)
                        && y.getYukkuriType() != this.getYukkuriType());
        others.sort(Comparator.comparingDouble(this::distanceToSqr));
        int myYoung = livingYoung(level, mine).size();
        for (YukkuriEntity other : others) {
            BlockPos theirs = other.nestPos;
            if (getNestOccupants(level, theirs).size() != 1) {
                continue; // not alone
            }
            int theirYoung = livingYoung(level, theirs).size();
            if (myYoung > 0 && theirYoung > 0) {
                continue; // both have little ones to look after
            }
            YukkuriEntity mover = myYoung > 0 ? this
                    : theirYoung > 0 ? other
                    : NestQuality.bestScore(level, theirs) >= NestQuality.bestScore(level, mine) ? this : other;
            BlockPos destination = mover == this ? theirs : mine;
            if (!mover.pregnant && !mover.isAbandoned(destination)) {
                mover.moveToNest(destination);
                return;
            }
        }
    }

    // Leaves its nest for another one: the old one is abandoned (whatever little ones are left there are on their own)
    private void moveToNest(BlockPos destination) {
        if (this.nestPos != null) {
            this.abandonedNests.put(this.nestPos.immutable(), this.level().getGameTime() + ABANDONED_MEMORY_TICKS);
        }
        this.setNestPos(destination);
        this.homeBlockedSince = -1;
        this.stashCheckTick = this.tickCount - STASH_CHECK_INTERVAL;
        this.route.clear();
        this.routeTarget = null;
        this.getNavigation().stop();
    }

    // ---- Food collecting and the nest stash ----

    public boolean isCarryingFood() {
        return !this.getMainHandItem().isEmpty();
    }

    // Adults may eat the stash when it is night (the end-of-day munch-munch the stockpile is sized for), when it is
    // raining and they are stuck at home, when they are hungry and haven't been able to find anything to eat all day,
    // when nearly starving, or while pregnant or just after giving birth. Babies may only once both parents are
    // dead; until then they have to be fed.
    public boolean canEatStash() {
        if (this.isBaby()) {
            return this.orphaned; // otherwise a parent feeds it (see FeedYoungGoal)
        }
        return this.isNightTime() || this.isRainyWeather() || this.foodSearchFailed()
                || (this.feedRole == FeedRole.KEEPER && this.hunger <= TRIP_HUNGER) // the wife eats what the husband brings
                || this.pregnant || this.postpartumTicks > 0 || this.hunger <= STARVING_HUNGER;
    }

    // Hungry, and it hasn't found a thing to eat for a good while: time to give up looking and use the stash
    private boolean foodSearchFailed() {
        return this.hunger <= TRIP_HUNGER && this.tickCount - this.lastFoodEventTick > NO_FOOD_STASH_TICKS;
    }

    // May this Yukkuri eat this particular item from the stash? Orphaned babies eat anything. Adults eat sweets whenever
    // they can (even when full), and anything else when canEatStash allows it.
    public boolean canEatStashItem(ItemStack stack) {
        if (this.isBaby()) {
            return this.orphaned;
        }
        // (canEatStash already covers starving). A sad one eats from the stash only when there is plenty.
        return stack.is(SWEETS) || this.canEatStash() || (this.canOvereat() && this.stashHasSurplus());
    }

    // The one test every stash lookup uses: something it can eat (or a sweet, which it can always eat) and may take
    private boolean canTakeFromStash(ItemStack stack) {
        return (this.canEat(stack) || this.isSweet(stack)) && this.canEatStashItem(stack);
    }

    // Is there anything in the stash at this nest that this Yukkuri is allowed (and hungry enough) to eat?
    public boolean hasEatableStash(BlockPos nest) {
        return this.level() instanceof ServerLevel level
                && NestStash.get(level).hasEatable(nest, this::canTakeFromStash);
    }

    // Eats one item from the stash at this nest: an adult takes sweets first, a baby leaves them for last. Returns what it ate (empty if nothing).
    public ItemStack eatFromStash(BlockPos nest) {
        if (!(this.level() instanceof ServerLevel level)) {
            return ItemStack.EMPTY;
        }
        ItemStack food = NestStash.get(level).takeOne(nest, this::canTakeFromStash,
                s -> this.isBaby() != s.is(SWEETS)); // adults go for the sweets first, babies leave them for last
        if (!food.isEmpty()) {
            this.eat(food);
            this.stashCheckTick = this.tickCount - STASH_CHECK_INTERVAL; // the stash has changed
        }
        return food;
    }

    // Home from a hunt: an adult eats what it brought back first, before it adds to the stash. It eats
    // sweets whenever it can, other food until it's full enough, and stashes what's left.
    private void eatFromHaul() {
        if (this.isBaby()) {
            return;
        }
        ItemStack carried = this.getMainHandItem();
        while (!carried.isEmpty() && hungerValue(carried) > 0
                && (carried.is(SWEETS) || this.hunger < HAUL_EAT_HUNGER
                || this.canOvereat())) { // sweets: whenever it can, even when full
            this.eatOneCarried(carried);
        }
    }

    // Eats one of what it is carrying, emptying its hand when that was the last
    private void eatOneCarried(ItemStack carried) {
        this.eat(carried);
        carried.shrink(1);
        if (carried.isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    // Away from home and not starving? Then food is carried back to the nest to munch-munch there, rather than eaten
    // where it lies. Starving Yukkuri, those without a nest, babies and those already near home eat straight away.
    public boolean prefersMunchAtHome() {
        return !this.isBaby()
                && this.nestPos != null
                && this.hunger > STARVING_HUNGER
                && this.distanceToSqr(Vec3.atCenterOf(this.nestPos)) > MUNCH_HOME_DISTANCE_SQR;
    }

    // Well-fed adults with a nest collect food for it, but only just enough: what the household will munch-munch by the
    // end of the day (see dailyFoodNeed). Once the stash holds that much they stop.
    public boolean wantsToStockUp() {
        return !this.isBaby()
                && this.nestPos != null
                && this.hunger > STARVING_HUNGER // a starving one eats, it doesn't stock up
                && this.stashNeedsFood();
    }

    // Is the stash short of what the household needs for the day (and not physically full)?
    // Goals ask this every tick, and working it out searches for the household and adds up the stash, so the answer
    // is kept for a second (and thrown away whenever the stash changes).
    private boolean stashNeedsFood() {
        if (this.nestPos == null) {
            return false;
        }
        if (this.tickCount - this.stashCheckTick >= STASH_CHECK_INTERVAL || !this.nestPos.equals(this.stashCheckNest)) {
            this.stashCheckTick = this.tickCount;
            this.stashCheckNest = this.nestPos;
            this.stashCheckResult = countStash(this.level(), this.nestPos) < STASH_CAPACITY
                    && stashFoodPoints(this.level(), this.nestPos) < dailyFoodNeed(this.level(), this.nestPos);
        }
        return this.stashCheckResult;
    }

    // How much hunger the food in the stash would fill
    public static int stashFoodPoints(Level level, BlockPos nest) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        return NestStash.get(serverLevel).sum(nest, stack -> hungerValue(stack) * stack.getCount());
    }

    // How much hunger the household at this nest loses in a day, i.e. what it must munch-munch by the end of it:
    // each adult a third of a bar (a pregnant one twice that), each little one a whole bar.
    public static int dailyFoodNeed(Level level, BlockPos nest) {
        int need = 0;
        for (YukkuriEntity adult : getNestOccupants(level, nest)) {
            if (!adult.isBaby()) {
                int perDay = (int) Math.ceil((double) TICKS_PER_DAY / ADULT_HUNGER_DECAY_TICKS);
                need += adult.pregnant ? perDay * PREGNANT_HUNGER_FACTOR : perDay;
            }
        }
        need += livingYoung(level, nest).size() * (TICKS_PER_DAY / BABY_HUNGER_DECAY_TICKS);
        return need;
    }

    // How many items are in the stash at this nest (it's kept with the world, see NestStash)
    public static int countStash(Level level, BlockPos nest) {
        return level instanceof ServerLevel serverLevel ? NestStash.get(serverLevel).count(nest) : 0;
    }

    // Eating comes before stockpiling: a Yukkuri that is getting hungry munch-munches what it is carrying, a bit at
    // a time, instead of holding it for the stash
    private void eatCarriedIfHungry() {
        ItemStack carried = this.getMainHandItem();
        if (this.isBaby() || carried.isEmpty() || this.hunger > TRIP_HUNGER || hungerValue(carried) <= 0) {
            return;
        }
        this.eatOneCarried(carried);
    }

    // Puts the carried food into the nest's stash. Anything that doesn't fit is dropped at the nest.
    public void storeCarriedFood() {
        this.eatFromHaul();
        ItemStack carried = this.getMainHandItem();
        if (carried.isEmpty() || this.nestPos == null || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack leftover = NestStash.get(level).insert(this.nestPos, carried, STASH_CAPACITY);
        if (!leftover.isEmpty()) {
            Block.popResource(level, this.nestPos, leftover);
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.stashCheckTick = this.tickCount - STASH_CHECK_INTERVAL; // the stash has changed
        this.playSound(SoundEvents.ITEM_PICKUP, 0.5f, 0.8f);
    }

    // No nest to take it to: just drop it
    public void dropCarriedFood() {
        ItemStack carried = this.getMainHandItem();
        if (!carried.isEmpty()) {
            this.spawnAtLocation(carried.copy());
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    // Blocks worth harvesting: ripe crops, flowers and sugar cane drop food; grass drops soft, firm and hard grass
    public static boolean isForageable(BlockState state) {
        if (state.is(BlockTags.CROPS)) {
            return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
        }
        return isGrass(state) || state.is(BlockTags.SMALL_FLOWERS) || state.is(BlockTags.TALL_FLOWERS)
                || state.is(Blocks.SUGAR_CANE);
    }

    public static boolean isGrass(BlockState state) {
        return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN);
    }

    // How many grass dango a grass block makes: the tall kinds give two
    public static int grassDangoCount(BlockState state) {
        return (state.is(Blocks.TALL_GRASS) || state.is(Blocks.LARGE_FERN)) ? 2 : 1;
    }

    // ---- Reproduction ----

    // Only viviparous so far. When stem reproduction is modeled, roll between the two here.
    private ReproductionMethod chooseReproductionMethod() {
        return ReproductionMethod.VIVIPAROUS;
    }

    // Weighted roll for the number of babies (1 to 5)
    private static int rollLitterSize(RandomSource random) {
        int total = 0;
        for (int weight : LITTER_WEIGHTS) {
            total += weight;
        }
        int roll = random.nextInt(total);
        for (int i = 0; i < LITTER_WEIGHTS.length; i++) {
            roll -= LITTER_WEIGHTS[i];
            if (roll < 0) {
                return i + 1;
            }
        }
        return 3;
    }

    // Called by BreedGoal once a pair has mated. Vanilla would spawn the baby right now. Here one parent becomes
    // pregnant instead; it waits at the nest, needs extra food, and the litter is born there later.
    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal mate) {
        // What vanilla does apart from the spawning: breeding cooldown, end love mode, hearts
        this.setAge(6000);
        mate.setAge(6000);
        this.resetLove();
        mate.resetLove();
        level.broadcastEntityEvent(this, (byte) 18);

        switch (this.chooseReproductionMethod()) {
            case VIVIPAROUS -> conceive(mate);
            case STEM -> conceive(mate); // not modeled yet, so it falls back to a live birth
        }
    }

    // One of the pair, picked at random, carries the litter. The litter size is decided now.
    private void conceive(Animal mate) {
        if (!(mate instanceof YukkuriEntity other)) {
            return;
        }
        // The first of a pair to get pregnant becomes the wife, and from then on she is the one who has the litters and
        // keeps house. If only one of them is already a wife, it is her; the other is the husband.
        YukkuriEntity mother = this.wife != other.wife ? (this.wife ? this : other)
                : this.random.nextBoolean() ? this : other;
        YukkuriEntity father = mother == this ? other : this;
        mother.wife = true;
        father.wife = false;

        mother.pregnant = true;
        mother.gestationTicks = GESTATION_TICKS;
        mother.litterSize = rollLitterSize(this.random);
        mother.pregnancyPartnerType = father.getYukkuriType();
        mother.pregnancyPartnerEyes = father.getEyeSet();
        mother.pregnancyPartnerLineage = father.getLineage();
        mother.pregnancyPartnerId = father.getUUID();

        mother.hunger = Math.max(0, mother.hunger - BREEDING_COST_BASE);
        father.hunger = Math.max(0, father.hunger - BREEDING_COST_BASE);
    }

    // Runs every tick on the server. The pregnancy only advances while the mother is fed well enough;
    // when it's over she gives birth at the nest (or anywhere, if she has no nest or is long overdue).
    private void tickPregnancy() {
        if (this.postpartumTicks > 0) {
            this.postpartumTicks--;
        }
        if (!this.pregnant) {
            return;
        }
        if (this.gestationTicks > 0) {
            if (this.hunger >= PREGNANCY_MIN_HUNGER) {
                this.gestationTicks--;
            }
            return;
        }
        this.gestationTicks--; // from here on it counts how overdue she is

        boolean atNest = this.nestPos != null
                && this.distanceToSqr(Vec3.atBottomCenterOf(this.nestPos)) <= 4.0;
        if (atNest || this.nestPos == null || this.gestationTicks <= -OVERDUE_BIRTH_TICKS) {
            this.giveBirth();
        }
    }

    // The litter appears at the nest and the mother pays the hunger cost for it
    private void giveBirth() {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos at = this.nestPos != null ? this.nestPos : this.blockPosition();
        YukkuriType otherType = this.pregnancyPartnerType != null ? this.pregnancyPartnerType : this.getYukkuriType();
        EyeSet otherEyes = this.pregnancyPartnerEyes != null ? this.pregnancyPartnerEyes : this.getEyeSet();
        Lineage.Parent mother = new Lineage.Parent(this.getUUID(), this.getYukkuriType(), this.getLineage());
        Lineage.Parent father = new Lineage.Parent(this.pregnancyPartnerId, otherType,
                this.pregnancyPartnerLineage != null ? this.pregnancyPartnerLineage : this.getLineage());
        int litter = Math.max(1, this.litterSize);
        long litterTag = level.getGameTime();

        for (int i = 0; i < litter; i++) {
            YukkuriEntity baby = this.createBaby(level, mother, father, this.getEyeSet(), otherEyes, this.nestPos);
            if (baby != null) {
                baby.litterId = litterTag;
                baby.moveTo(at.getX() + 0.5 + (this.random.nextDouble() - 0.5) * 0.8, at.getY(),
                        at.getZ() + 0.5 + (this.random.nextDouble() - 0.5) * 0.8, 0.0f, 0.0f);
                level.addFreshEntityWithPassengers(baby);
            }
        }

        this.hunger = Math.max(0, this.hunger - litter * BREEDING_COST_PER_BABY);
        this.pregnant = false;
        this.litterSize = 0;
        this.pregnancyPartnerType = null;
        this.pregnancyPartnerEyes = null;
        this.pregnancyPartnerLineage = null;
        this.pregnancyPartnerId = null;
        this.gestationTicks = 0;
        this.postpartumTicks = POSTPARTUM_TICKS;
        level.broadcastEntityEvent(this, (byte) 18);
        this.playSound(SoundEvents.SLIME_SQUISH, 1.0f, 1.0f);
    }

    // A baby of the two parents: a kind from one of them (or their hybrid), stats blended from both (see Lineage),
    // born at (and remembering) the given nest
    @Nullable
    private YukkuriEntity createBaby(ServerLevel level, Lineage.Parent parentA, Lineage.Parent parentB,
                                     EyeSet eyesA, EyeSet eyesB, @Nullable BlockPos home) {
        YukkuriEntity baby = ModEntities.YUKKURI.create(level);
        if (baby == null) {
            return null;
        }
        baby.setBaby(true);
        baby.setYukkuriType(YukkuriType.offspring(parentA.species(), parentB.species(), this.random));
        baby.lineage = Lineage.inherit(parentA, parentB, this.random);
        // One parent's eyes, with a small chance of a random look (a mutation)
        baby.setEyeSet(this.random.nextFloat() < EYE_MUTATION_CHANCE
                ? EyeSet.random(this.random)
                : (this.random.nextBoolean() ? eyesA : eyesB));
        baby.homeNestPos = home;
        baby.putOnAccessory();
        return baby;
    }

    // ---- Carrying food ----

    // Most items in hand at once: Marisa carries more while she's wearing her hat
    public int getCarryLimit() {
        return this.isWearingHat() ? CARRY_LIMIT + HAT_CARRY_BONUS : CARRY_LIMIT;
    }

    // Puts items in hand, or adds them to what's already carried if it's the same thing. False if there's no room.
    @SuppressWarnings("UnusedReturnValue")
    public boolean tryCarry(ItemStack stack) {
        ItemStack held = this.getMainHandItem();
        int limit = this.getCarryLimit();
        if (held.isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, stack.copyWithCount(Math.min(stack.getCount(), limit)));
        } else if (ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < limit) {
            int total = Math.min(held.getCount() + stack.getCount(), limit);
            this.setItemSlot(EquipmentSlot.MAINHAND, held.copyWithCount(total));
        } else {
            return false;
        }
        this.lastCarryTick = this.tickCount;
        return true;
    }

    // Carrying grass dango with room for more
    public boolean canCarryMoreDango() {
        ItemStack held = this.getMainHandItem();
        return held.is(ModItems.GRASS_DANGO) && held.getCount() < this.getCarryLimit();
    }

    // Time to take it to the nest? Anything but grass dango goes straight away. Dango are batched up, because
    // each grass block only makes one or two: it goes once it has a handful, or after it stops finding more.
    public boolean isReadyToStore() {
        ItemStack held = this.getMainHandItem();
        if (!held.is(ModItems.GRASS_DANGO)) {
            return true;
        }
        return held.getCount() >= Math.min(DANGO_BATCH, this.getCarryLimit())
                || this.tickCount - this.lastCarryTick >= DANGO_STORE_DELAY;
    }

    // 1. Static method taking (Level, BlockPos): used by the shelter goal to judge a spot
    public static boolean isRainingAt(Level level, BlockPos pos) {
        if (!level.isRaining()) {
            return false;
        }
        if (level.isRainingAt(pos.above())) {
            return true;
        }
        return level.getBlockState(pos).getBlock() instanceof DoublePlantBlock
                && level.isRainingAt(pos.above(2));
    }

    // 2. Instance method: is this Yukkuri being rained on right now? Used by the shelter goal and rain damage
    public boolean isInRain() {
        return isRainingAt(this.level(), this.blockPosition());
    }

    // ---- Growing up and leaving home ----

    public boolean isAdolescent() {
        return this.isBaby() && !this.isNewborn(); // the middle stage: Pkokuri
    }

    // Only newborns are kept near the nest they were born at
    public boolean isLeashed() {
        return this.staysNearNest() && this.homeNestPos != null;
    }

    // The nest this Yukkuri was born at, until it settles at one of its own
    @Nullable
    public BlockPos getNatalNestPos() {
        return this.homeNestPos;
    }

    public double getDispersalDistance() {
        return DISPERSAL_DISTANCE;
    }

    // An adult with no nest that was born at one: it has to leave and find its own territory
    public boolean isDispersing() {
        return !this.isBaby() && this.nestPos == null && this.homeNestPos != null;
    }

    // May this Yukkuri settle here? A young adult may not settle near the nest it was born at.
    public boolean isFarEnoughFromNatal(BlockPos pos) {
        if (this.isBaby() || this.nestPos != null || this.homeNestPos == null) {
            return true; // only a young adult looking for its first nest is restricted
        }
        return this.homeNestPos.distSqr(pos) >= DISPERSAL_DISTANCE * DISPERSAL_DISTANCE;
    }

    // During the adolescent stage a Yukkuri picks up its parents' knowledge of food sites whenever it's near
    // them, so it already knows where to go when it grows up and leaves
    private void learnFoodFromParents() {
        if (!this.isAdolescent() || this.homeNestPos == null) {
            return;
        }
        for (YukkuriEntity parent : getNestOccupants(this.level(), this.homeNestPos)) {
            if (!parent.isBaby() && this.distanceToSqr(parent) <= 100.0) {
                this.mergeFoodMemory(parent.foodSites);
                this.mergeMapMemory(parent);
            }
        }
    }

    public List<FoodSite> getFoodSites() {
        return this.foodSites;
    }

    // ---- Remembering where food was found ----

    public int getLastFoodEventTick() {
        return this.lastFoodEventTick;
    }

    @Nullable
    private FoodSite findSiteNear(BlockPos pos) {
        for (FoodSite site : this.foodSites) {
            if (site.pos.distSqr(pos) <= SITE_MERGE_RADIUS_SQR) {
                return site;
            }
        }
        return null;
    }

    // Called whenever this Yukkuri finds or eats food: adds the place to its memory, or strengthens it
    public void rememberFood(BlockPos pos) {
        if (this.isAtOwnHome(pos)) {
            return; // food lying around its own nest (spilled stash, leftovers) isn't somewhere to hunt
        }
        this.lastFoodEventTick = this.tickCount;
        this.explored.clearStrikes(pos); // there is food here: it is worth going back to after all
        FoodSite site = this.findSiteNear(pos);
        if (site == null) {
            site = new FoodSite(pos.immutable());
            site.wins = 1;
            this.foodSites.add(site);
            this.trimFoodSites();
        } else {
            site.wins = Math.min(site.wins + 1, 20);
            site.fails = 0;
            site.tookSome(); // there is a little less here than it last counted
        }
        this.anchorSite(site);
    }

    // A hunting ground is a waypoint too: when it is standing at one, it makes sure there is a waypoint right on
    // the spot, joined to the waypoints it just walked along, so routes can lead straight to the ground
    public void anchorSite(FoodSite site) {
        if (this.staysNearNest() || this.distanceToSqr(Vec3.atBottomCenterOf(site.pos)) > ANCHOR_NEAR_SQR
                || !this.isTrulyNear(site.pos)) {
            return; // not at it, or not on its side of a wall
        }
        long now = this.level().getGameTime();
        WaypointMap.Node anchor = this.waypoints.ensureAnchor(site.pos, now, ANCHOR_RADIUS_SQR);
        if (this.lastWaypoint != null && this.lastWaypoint != anchor
                && this.lastWaypoint.pos.distSqr(anchor.pos) <= WAYPOINT_LINK_MAX_SQR) {
            this.waypoints.link(this.lastWaypoint, anchor);
        }
        for (WaypointMap.Node near : this.waypoints.nearby(this.blockPosition(), WaypointMap.MERGE_RADIUS_SQR, 3, this.tickCount)) {
            if (near != anchor && near.pos.distSqr(anchor.pos) <= WAYPOINT_LINK_MAX_SQR && this.isTrulyNear(near.pos)) {
                this.waypoints.link(near, anchor);
            }
        }
        this.lastWaypoint = anchor;
    }

    // Forget the least useful places once there are too many
    // Is this spot right at its own nest or birth nest? Its own stockpile is not a Mr. Hunting Ground.
    private boolean isAtOwnHome(BlockPos pos) {
        return (this.nestPos != null && this.nestPos.distSqr(pos) <= OWN_HOME_IGNORE_SQR)
                || (this.homeNestPos != null && this.homeNestPos.distSqr(pos) <= OWN_HOME_IGNORE_SQR);
    }

    private void trimFoodSites() {
        while (this.foodSites.size() > MAX_FOOD_SITES) {
            FoodSite worst = this.foodSites.getFirst();
            for (FoodSite site : this.foodSites) {
                if (site.quality() < worst.quality()) {
                    worst = site;
                }
            }
            this.foodSites.remove(worst);
        }
    }

    // Takes in another Yukkuri's memories (copies, so the two don't share objects)
    private void mergeFoodMemory(List<FoodSite> others) {
        for (FoodSite other : others) {
            if (this.isAtOwnHome(other.pos)) {
                continue;
            }
            FoodSite mine = this.findSiteNear(other.pos);
            if (mine == null) {
                this.foodSites.add(other.copy());
            } else {
                mine.wins = Math.max(mine.wins, other.wins);
                if (other.lastVisit > mine.lastVisit) {
                    // They were there more recently, so what they found there is more up to date
                    mine.fails = other.fails;
                    mine.depletedUntil = other.depletedUntil;
                    mine.lastVisit = other.lastVisit;
                }
                if (other.surveyed > mine.surveyed) {
                    mine.known = other.known;
                    mine.surveyed = other.surveyed;
                    if (other.known > 0) {
                        mine.depletedUntil = 0; // they saw food there more recently than it came up empty
                        mine.fails = 0;
                    }
                }
            }
        }
        this.trimFoodSites();
    }

    // When a pair are together at their nest, they tell each other everywhere they've found food
    private void shareFoodWithMate() {
        if (this.isBaby() || this.nestPos == null
                || this.distanceToSqr(Vec3.atCenterOf(this.nestPos)) > 64.0) {
            return; // only at home, within 8 blocks of the nest
        }
        for (YukkuriEntity mate : getNestOccupants(this.level(), this.nestPos)) {
            if (mate != this && !mate.isBaby() && this.distanceToSqr(mate) <= 100.0) {
                mate.mergeFoodMemory(this.foodSites);
                this.mergeFoodMemory(mate.foodSites);
                mate.mergeMapMemory(this);
                this.mergeMapMemory(mate);
            }
        }
    }

    // Does this Yukkuri want to go and get food? Hungry enough, or full and fetching food for the nest stash.
    // Needs a nest to come back to.
    public boolean needsFood() {
        if (this.cannotForage() || this.getHomePos() == null || this.shouldStayHome()) {
            return false;
        }
        if (this.hunger <= TRIP_HUNGER) {
            return true;
        }
        return this.stashNeedsFood(); // (hunger is above TRIP_HUNGER here, so it isn't starving)
    }

    // Wants food and remembers somewhere it might be: set off for it (see RevisitFoodGoal)
    public boolean wantsFoodTrip() {
        return !this.foodSites.isEmpty() && this.needsFood();
    }

    // Wants food and has nowhere good to try: go and look in new places (see ExploreForFoodGoal)
    public boolean wantsToExplore() {
        return this.needsFood() && this.pickFoodSite() == null;
    }

    // The best place to go: reliable and close beats far or disappointing. Skips places it's already
    // near (the normal food goals cover those) and ones that came up empty and are still being left alone.
    @Nullable
    public FoodSite pickFoodSite() {
        long now = this.level().getGameTime();
        BlockPos here = this.blockPosition();
        FoodSite best = null;
        double bestScore = -Double.MAX_VALUE;
        for (FoodSite site : this.foodSites) {
            double distance = Math.sqrt(site.pos.distSqr(here));
            if (distance <= TRIP_MIN_DISTANCE) {
                continue;
            }
            if (now < site.depletedUntil) {
                continue; // it came up empty recently: leave it alone for a while
            }
            if (now < site.unreachableUntil) {
                continue; // the last trip couldn't get there: give it a little while
            }
            Abundance abundance = site.abundance();
            if (site.isSurveyed() && abundance.ordinal() <= Abundance.SOME.ordinal()
                    && now - site.surveyed < SOME_RETURN_WAIT_TICKS && this.hunger > STARVING_HUNGER) {
                continue; // it only left a little there: wait for it to grow back, unless it's starving
            }
            double score = site.quality() - distance / 32.0
                    + (abundance == Abundance.LOTS_AND_LOTS ? LOTS_AND_LOTS_SCORE_BONUS
                    : abundance == Abundance.LOTS ? LOTS_SCORE_BONUS : 0.0);
            if (score > bestScore) {
                bestScore = score;
                best = site;
            }
        }
        return best;
    }

    // After a trip: a site that gave food is trusted again. One that came up empty is left alone for longer each
    // time (3 minutes, then 6, ...) and forgotten after MAX_SITE_FAILS empty visits in a row.
    public void noteTripResult(FoodSite site, boolean foundFood) {
        long now = this.level().getGameTime();
        site.lastVisit = now;
        if (foundFood) {
            site.fails = 0;
            site.depletedUntil = 0;
            return;
        }
        site.fails++;
        if (site.fails >= MAX_SITE_FAILS) {
            this.foodSites.remove(site);
            this.explored.forsake(site.pos); // came up empty over and over: never going back
            return;
        }
        site.depletedUntil = now + (SITE_BACKOFF_TICKS << (site.fails - 1));
    }

    // The trip couldn't reach the site. Not a sign that it is empty, so no failure is counted: just a short rest
    public void noteTripBlocked(FoodSite site) {
        long now = this.level().getGameTime();
        site.lastVisit = now;
        site.unreachableUntil = Math.max(site.unreachableUntil, now + SITE_BLOCKED_REST_TICKS);
    }

    // Free to go along on a partner's trip: an adult at its nest with no litter to look after (no babies, not
    // pregnant), who is allowed out and would actually gather food there.
    private boolean isFreeToJoinTrip() {
        return !this.isBaby() && this.nestPos != null && !this.pregnant && this.postpartumTicks <= 0
                && !this.shouldStayHome() && countLitters(this.level(), this.nestPos) == 0
                && this.hunger > STARVING_HUNGER
                && this.stashNeedsFood();
    }

    // Heading for a hunting ground with lots and lots of food: tells its partner, if it has one at the nest and
    // neither has babies to look after, so the two can bring back more in one trip
    public void inviteMateTo(FoodSite site) {
        if (this.nestPos == null || !this.isFreeToJoinTrip()) {
            return;
        }
        for (YukkuriEntity mate : getNestOccupants(this.level(), this.nestPos)) {
            if (mate == this || mate.isBaby() || mate.tripInvitation != null
                    || this.distanceToSqr(mate) > INVITE_RANGE_SQR || !mate.isFreeToJoinTrip()) {
                continue;
            }
            mate.mergeFoodMemory(List.of(site));
            FoodSite theirs = mate.findSiteNear(site.pos);
            if (theirs != null) {
                mate.tripInvitation = theirs;
                mate.tripInvitationUntil = mate.tickCount + INVITE_TICKS;
            }
        }
    }

    // The ground its partner invited it to, if it can still go (the invitation is used up by asking)
    @Nullable
    public FoodSite takeTripInvitation() {
        FoodSite site = this.tripInvitation;
        this.tripInvitation = null;
        if (site == null || this.tickCount > this.tripInvitationUntil || !this.isFreeToJoinTrip()
                || !this.foodSites.contains(site)) {
            return null;
        }
        return site;
    }

    // Still free to carry on with a trip it was invited on
    public boolean canKeepJoiningTrip() {
        return this.isFreeToJoinTrip();
    }

    // Counts the food around a Mr. Hunting Ground and remembers the biggest pile of any one kind: loose items of a
    // kind add up, and so do plants of a kind (see Abundance for what counts as lots). Used when it arrives, and to
    // tell a ground that is really empty from one the food goals just haven't got to yet.
    public Abundance surveyFood(FoodSite site) {
        Level level = this.level();
        BlockPos center = site.pos;
        Map<Object, Integer> counts = new HashMap<>();
        AABB area = new AABB(center).inflate(SITE_LOOK_RANGE, SITE_LOOK_HEIGHT, SITE_LOOK_RANGE);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area,
                entity -> entity.isAlive() && hungerValue(entity.getItem()) > 0)) {
            counts.merge(item.getItem().getItem(), item.getItem().getCount(), Integer::sum);
        }
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-SITE_LOOK_RANGE, -SITE_LOOK_HEIGHT, -SITE_LOOK_RANGE),
                center.offset(SITE_LOOK_RANGE, SITE_LOOK_HEIGHT, SITE_LOOK_RANGE))) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (blockHungerValue(state) > 0 || isForageable(state)) {
                counts.merge(state.getBlock(), 1, Integer::sum);
            }
        }
        int biggest = 0;
        for (int count : counts.values()) {
            biggest = Math.max(biggest, count);
        }
        site.seen(biggest, level.getGameTime());
        if (biggest > 0) {
            site.depletedUntil = 0; // there is food here after all, so it isn't resting any more
            site.fails = 0;
        }
        return site.abundance();
    }

    // Tidies its memory of the map: merges waypoints that are the same place, forgets dangling ones nobody uses,
    // and throws away explored and blocked areas whose memory has run out
    private void tidyMapMemory() {
        long now = this.level().getGameTime();
        List<BlockPos> keep = new ArrayList<>();
        keep.add(this.blockPosition());
        keep.add(this.getHomePos());
        keep.add(this.nestPos);
        for (FoodSite site : this.foodSites) {
            keep.add(site.pos);
        }
        WaypointMap.Result result = this.waypoints.compact(now, DEAD_END_EXPIRY, this::isSameSpot,
                MEMORY_TIDY_TESTS, keep.toArray(new BlockPos[0]));
        if (!result.replaced().isEmpty()) {
            this.lastWaypoint = result.resolve(this.lastWaypoint);
            this.rejectedWaypoints.clear();
            this.rejectedEnds.clear();
            this.lastRouteEnd = null;
        }
        this.explored.pruneExpired(now, EXPLORED_EXPIRY, DEAD_END_EXPIRY);
    }

    // ---- Walking safely, and remembering the way home ----

    // Walks toward a spot only if a real walking route to it exists. Without this check, a path to a spot
    // behind a wall just leads to the nearest point, and the Yukkuri pushes against the wall.
    public boolean walkTo(double x, double y, double z, double speed, int accuracy) {
        Path path = this.getNavigation().createPath(BlockPos.containing(x, y, z), accuracy);
        if (path != null && path.canReach()) {
            return this.getNavigation().moveTo(path, speed);
        }
        return false;
    }

    // Is there a real walking route to this spot (ending within `accuracy` blocks of it)?
    public boolean canWalkTo(BlockPos pos, int accuracy) {
        return this.walkDistance(pos, accuracy) >= 0;
    }

    // The nearest of these things that the Yukkuri can actually walk to (it only tests the closest few)
    public <T extends Entity> T nearestReachable(List<T> candidates, int accuracy) {
        candidates.sort(Comparator.comparingDouble(this::distanceToSqr));
        int tested = 0;
        for (T candidate : candidates) {
            if (tested++ >= 5) {
                break;
            }
            if (this.canWalkTo(candidate.blockPosition(), accuracy)) {
                return candidate;
            }
        }
        return null;
    }

    // ---- Telling places apart (this is what lets them cope with mazes) ----

    // Steps in the walking route to a spot, or -1 if there's no route
    private int walkDistance(BlockPos pos, int accuracy) {
        Path path = this.getNavigation().createPath(pos, accuracy);
        return (path != null && path.canReach()) ? path.getNodeCount() : -1;
    }

    // Is there nothing solid between two spots?
    private boolean hasClearLine(BlockPos a, BlockPos b) {
        Level level = this.level();
        if (!level.isLoaded(a) || !level.isLoaded(b)) {
            return false; // never reach into chunks that aren't loaded
        }
        Vec3 from = Vec3.atBottomCenterOf(a).add(0.0, 0.3, 0.0);
        Vec3 to = Vec3.atBottomCenterOf(b).add(0.0, 0.3, 0.0);
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    // Used when merging two Yukkuri's maps (no walking involved): the same place if they're at about the same
    // height and there's no wall between them
    private boolean isSameSpot(BlockPos a, BlockPos b) {
        return Math.abs(a.getY() - b.getY()) <= 2 && this.hasClearLine(a, b);
    }

    // Is this spot really where the Yukkuri is? Close together isn't enough: the next corridor of a maze is a
    // few blocks away through a wall, but a long way round, so it's a different place.
    // It must also be in plain sight: with nothing solid in between, so a wall always keeps two spots apart.
    private boolean isTrulyNear(BlockPos pos) {
        return this.hasClearLine(this.blockPosition(), pos) && this.walkIsShort(pos);
    }

    // Is the walk to this spot not much longer than the straight line?
    private boolean walkIsShort(BlockPos pos) {
        int steps = this.walkDistance(pos, 1);
        if (steps < 0) {
            return false;
        }
        double straight = Math.sqrt(this.blockPosition().distSqr(pos));
        return steps <= straight * MAZE_DETOUR_FACTOR + MAZE_DETOUR_SLACK;
    }

    // Takes in another Yukkuri's waypoints and explored areas
    private void mergeMapMemory(YukkuriEntity other) {
        this.waypoints.mergeFrom(other.waypoints, this.level().getGameTime(), this::isSameSpot,
                this::hasClearLine, WAYPOINT_LINK_MAX_SQR, this.getHomePos(), this.blockPosition());
        this.explored.mergeFrom(other.explored);
    }

    // Remembers the ground it walks: a waypoint every few blocks, linked to the one before. A waypoint that
    // lands near an old one reuses it, but only if it's really the same place (see isTrulyNear), so paths that
    // cross or pass close join up and make shortcuts, and corridors either side of a wall stay separate.
    private void updateWaypoints() {
        if (this.staysNearNest()) {
            return;
        }
        long now = this.level().getGameTime();
        BlockPos here = this.blockPosition();
        BlockPos previous = this.previousWaypointSample; // where it was at the last update
        this.previousWaypointSample = here;

        WaypointMap.Node near = null;
        for (WaypointMap.Node candidate : this.waypoints.nearby(here, WaypointMap.MERGE_RADIUS_SQR, 4, this.tickCount)) {
            if (candidate == this.lastWaypoint) {
                near = candidate;
                break;
            }
            Integer rejectedUntil = this.rejectedWaypoints.get(candidate);
            if (rejectedUntil != null && rejectedUntil > this.tickCount) {
                continue;
            }
            if (this.isTrulyNear(candidate.pos)) {
                near = candidate;
                break;
            }
            if (this.rejectedWaypoints.size() > 32) {
                this.rejectedWaypoints.clear();
            }
            this.rejectedWaypoints.put(candidate, this.tickCount + REJECT_CACHE_TICKS);
        }

        if (near != null) {
            near.lastUsed = now;
            // Links only join waypoints with nothing solid between them, so a wall never gets a link through it
            if (this.lastWaypoint != null && this.lastWaypoint != near
                    && this.lastWaypoint.pos.distSqr(near.pos) <= WAYPOINT_LINK_MAX_SQR
                    && this.hasClearLine(this.lastWaypoint.pos, near.pos)) {
                this.waypoints.link(this.lastWaypoint, near);
            }
            this.lastWaypoint = near;
        } else {
            // Turning a corner: the last waypoint can no longer see where it is, but could see where it was a moment ago,
            // so a waypoint goes at the corner. Every link then runs along a clear line.
            if (this.lastWaypoint != null && previous != null
                    && this.lastWaypoint.pos.distSqr(previous) >= WAYPOINT_CORNER_MIN_SQR
                    && !this.hasClearLine(this.lastWaypoint.pos, here)
                    && this.hasClearLine(this.lastWaypoint.pos, previous)) {
                WaypointMap.Node corner = this.waypoints.add(previous, now);
                this.waypoints.link(this.lastWaypoint, corner);
                this.lastWaypoint = corner;
            }
            if (this.lastWaypoint == null || this.lastWaypoint.pos.distSqr(here) >= WAYPOINT_SPACING_SQR) {
                WaypointMap.Node created = this.waypoints.add(here, now);
                if (this.lastWaypoint != null && this.lastWaypoint.pos.distSqr(here) <= WAYPOINT_LINK_MAX_SQR
                        && (this.hasClearLine(this.lastWaypoint.pos, here) || this.walkIsShort(this.lastWaypoint.pos))) {
                    this.waypoints.link(this.lastWaypoint, created);
                }
                this.lastWaypoint = created;
                this.waypoints.prune(this.getHomePos(), here);
            }
        }
    }

    // Plans a route to somewhere it has been, along its waypoints from where it is now (home, usually). It compares
    // several waypoints near the destination to finish at, and several to start from, and takes the combination with
    // the shortest total trip: the real walk to the start, the route along the links, and the last bit to the
    // destination (a lot more if there's a wall in the way, so it finishes on the side it can actually get in from).
    // A finishing waypoint that has already led to a dead stop is skipped (see rejectRouteEnd).
    // Leaves the route empty if there isn't one.
    private void planRoute(BlockPos target) {
        this.route.clear();
        this.routeTarget = target;
        this.lastReachedWaypoint = null;
        this.lastRouteEnd = null;
        this.nextRoutePlanTick = this.tickCount + ROUTE_REPLAN_TICKS;

        List<WaypointMap.Node> endCandidates = new ArrayList<>();
        WaypointMap.Node exact = this.waypoints.nearest(target, 4.0); // a hunting ground is a waypoint of its own
        if (exact != null && exact.avoidUntil <= this.tickCount
                && this.rejectedEnds.getOrDefault(exact, 0) <= this.tickCount) {
            endCandidates.add(exact);
        }
        for (WaypointMap.Node candidate : this.waypoints.nearby(target, ROUTE_TARGET_RADIUS_SQR,
                ROUTE_END_CANDIDATES + this.rejectedEnds.size(), this.tickCount)) {
            Integer until = this.rejectedEnds.get(candidate);
            if ((until == null || until <= this.tickCount) && !endCandidates.contains(candidate)
                    && endCandidates.size() < ROUTE_END_CANDIDATES) {
                endCandidates.add(candidate);
            }
        }
        if (endCandidates.isEmpty()) {
            return;
        }

        // The ways to start from: waypoints it can really walk to from here
        List<WaypointMap.Node> starts = new ArrayList<>();
        List<Integer> walks = new ArrayList<>();
        for (WaypointMap.Node start : this.waypoints.nearby(this.blockPosition(), ROUTE_START_RADIUS_SQR,
                ROUTE_START_CANDIDATES, this.tickCount)) {
            int walk = this.walkDistance(start.pos, 2);
            if (walk >= 0) { // otherwise it can't get to that one from here (it may be behind a wall)
                starts.add(start);
                walks.add(walk);
            }
        }

        List<BlockPos> bestPath = null;
        WaypointMap.Node bestEnd = null;
        double bestTotal = Double.MAX_VALUE;
        for (WaypointMap.Node end : endCandidates) {
            double last = Math.sqrt(end.pos.distSqr(target));
            double finish = this.hasClearLine(end.pos, target) ? last : last * 3.0 + 10.0;
            for (int i = 0; i < starts.size(); i++) {
                List<BlockPos> path = this.waypoints.route(starts.get(i), end, this.tickCount);
                if (path == null) {
                    continue;
                }
                double total = walks.get(i) + WaypointMap.length(path) + finish;
                if (total < bestTotal) {
                    bestTotal = total;
                    bestPath = path;
                    bestEnd = end;
                }
            }
        }
        if (bestPath != null) {
            this.route.addAll(bestPath);
            this.lastRouteEnd = bestEnd;
        }

        // If the second waypoint is genuinely close by (not a long way round), skip the first
        if (this.route.size() >= 2) {
            int walk = this.walkDistance(this.route.get(1), 2);
            double straight = Math.sqrt(this.distanceToSqr(Vec3.atBottomCenterOf(this.route.get(1))));
            if (walk >= 0 && straight <= 16.0 && walk <= straight * MAZE_DETOUR_FACTOR + MAZE_DETOUR_SLACK) {
                this.route.removeFirst();
            }
        }
    }

    // The route ran out and it still can't walk the last bit to where it wanted to go (a wall, say): the waypoint it
    // finished at is on the wrong side. It won't be used to finish at for a while, and the route is planned again, so
    // it tries the next way in. False if there was no route to blame.
    public boolean rejectRouteEnd() {
        if (this.lastRouteEnd == null) {
            return false;
        }
        this.rejectedEnds.put(this.lastRouteEnd, this.tickCount + ROUTE_END_REJECT_TICKS);
        this.lastRouteEnd = null;
        this.route.clear();
        this.nextRoutePlanTick = 0;
        return true;
    }

    // Takes one step along the route to a place it has been. Returns false when it has no route (or has run out
    // of waypoints), and the caller should walk straight there instead.
    public boolean followRouteTo(BlockPos target, double speed) {
        if (this.waypoints.isEmpty()) {
            return false;
        }
        if (!target.equals(this.routeTarget) || this.route.isEmpty() || this.tickCount >= this.nextRoutePlanTick) {
            this.planRoute(target);
        }
        while (!this.route.isEmpty()
                && this.distanceToSqr(Vec3.atBottomCenterOf(this.route.getFirst())) <= WAYPOINT_REACHED_SQR) {
            BlockPos reached = this.route.removeFirst(); // reached it: on to the next one
            this.lastReachedWaypoint = reached;
            WaypointMap.Node node = this.waypoints.nearest(reached, 1.0);
            if (node != null) {
                node.failures = 0;
            }
        }
        if (this.route.isEmpty()) {
            return false;
        }
        BlockPos next = this.route.getFirst();
        if (this.watchRouteProgress(next)) {
            this.routeUsedTick = this.tickCount;
            return true; // it gave up on this link and cut it: it plans again on the next call
        }
        this.routeUsedTick = this.tickCount;
        if (!this.walkTo(next.getX() + 0.5, next.getY(), next.getZ() + 0.5, speed, 2)) {
            this.handleBlockedWaypoint(next);
        }
        return true;
    }

    // Watches that it really is getting closer to the next waypoint. If it makes no headway for a few seconds
    // (something blocks the way even though a path looked possible), the link is cut at once. True if it did.
    private boolean watchRouteProgress(BlockPos next) {
        double distance = Math.sqrt(this.distanceToSqr(Vec3.atBottomCenterOf(next)));
        boolean resumed = this.tickCount - this.routeUsedTick > ROUTE_STALE_TICKS; // it was off doing something else
        if (!next.equals(this.watchedWaypoint) || resumed) {
            this.watchedWaypoint = next;
            this.watchBest = distance;
            this.watchTick = this.tickCount;
            return false;
        }
        if (distance < this.watchBest - 1.0) {
            this.watchBest = distance;
            this.watchTick = this.tickCount;
            return false;
        }
        if (this.tickCount - this.watchTick >= ROUTE_STUCK_TICKS) {
            this.handleBlockedWaypoint(next);
            return true;
        }
        return false;
    }

    // It can't get to the next waypoint. The link it was following is no good (it joins two sides of a wall, or
    // something is in the way), so it is cut at once: any waypoint it is standing at or has just left that links to
    // the one it can't reach loses that link. Both waypoints are kept. If it isn't at any waypoint that links to it,
    // the waypoint is marked to avoid for a while, and forgotten if it keeps failing.
    private void handleBlockedWaypoint(BlockPos next) {
        WaypointMap.Node bad = this.waypoints.nearest(next, 1.0);
        if (bad != null) {
            boolean cut = false;
            WaypointMap.Node from = this.lastReachedWaypoint != null
                    ? this.waypoints.nearest(this.lastReachedWaypoint, 1.0) : null;
            if (from != null && from != bad && from.links.contains(bad)) {
                this.waypoints.unlink(from, bad);
                cut = true;
            }
            // Not at a waypoint it reached on this route? Then any waypoint it is close to that links to the bad one
            for (WaypointMap.Node near : this.waypoints.nearby(this.blockPosition(), BLOCKED_LINK_CUT_SQR, 6, Integer.MAX_VALUE)) {
                if (near != bad && near.links.contains(bad)) {
                    this.waypoints.unlink(near, bad);
                    cut = true;
                }
            }
            if (!cut) {
                bad.failures++;
                bad.avoidUntil = this.tickCount + NODE_AVOID_TICKS;
                if (bad.failures >= MAX_NODE_FAILURES && !bad.anchor) {
                    if (bad == this.lastWaypoint) {
                        this.lastWaypoint = null;
                    }
                    this.waypoints.remove(bad);
                }
            }
        }
        this.route.clear();
        this.lastReachedWaypoint = null;
        this.watchedWaypoint = null;
        this.nextRoutePlanTick = 0; // plan again right away
    }

    // The way home: along the waypoints it knows. False when it's already close, or has no known route.
    public boolean followRouteHome(double speed) {
        BlockPos home = this.getHomePos();
        if (home == null || this.distanceToSqr(Vec3.atBottomCenterOf(home)) <= HOME_CLOSE_SQR) {
            return false;
        }
        return this.followRouteTo(home, speed);
    }

    // The centre of the nearest area it hasn't been to (or hasn't been to for a long time) that borders ground
    // it knows, looking outward from home. Null if it has covered everything within range.
    @Nullable
    public BlockPos pickExploreTarget() {
        Level level = this.level();
        BlockPos around = this.nestPos != null ? this.nestPos : this.blockPosition();
        return this.explored.pickFrontier(this.blockPosition(), around, level.getGameTime(), EXPLORED_EXPIRY, DEAD_END_EXPIRY,
                EXPLORE_RADIUS_CELLS, this.random, level::isLoaded); // only places in loaded chunks
    }

    // Marks an area as looked at
    // It went to an area and looked around, and found nothing: a strike against it. Three strikes (here, or from
    // not being able to get there) and it never explores there again.
    public void markAreaBarren(BlockPos pos) {
        this.explored.addStrike(pos);
    }

    public void markAreaExplored(BlockPos pos) {
        this.explored.markVisited(pos, this.level().getGameTime());
    }

    // It couldn't get to this area, so it can't explore any further this way: the waypoint it was at is labelled a
    // dead end, and the area is written off for a while. That keeps it from trying new areas beyond it one after
    // another (they'd all be blocked off too). Both wear off after a while, in case the way gets opened up.
    public void markDeadEnd(BlockPos blocked) {
        long now = this.level().getGameTime();
        this.explored.markBlocked(blocked, now);
        WaypointMap.Node here = this.waypoints.nearest(this.blockPosition(), DEAD_END_LABEL_RANGE_SQR);
        if (here != null) {
            this.waypoints.markDeadEnd(here, now);
        }
    }

    // Ready pairs start courting by themselves, no player needed. Both partners go into love mode together;
    // then GoToNestGoal and BreedGoal bring them together at the nest.
    private void tryAutoBreed() {
        if (this.isBaby() || this.getAge() != 0 || this.isInLove() || !this.canFallInLove()) {
            return; // canFallInLove() also needs: full, has a nest, and shares it with a different type
        }
        if (this.random.nextInt(2) != 0) {
            return;
        }
        for (YukkuriEntity other : getNestOccupants(this.level(), this.nestPos)) {
            if (other != this && !other.isBaby() && other.getAge() == 0 && !other.isInLove()
                    && other.getYukkuriType() != this.getYukkuriType() && other.isFull() && !other.pregnant) {
                this.setInLove(null);
                other.setInLove(null);
                return;
            }
        }
    }

    // ---- Home, night and the leash ----

    // Where this Yukkuri belongs: an adult's own nest, or the nest a baby was born at. Null if it has none.
    @Nullable
    public BlockPos getHomePos() {
        return this.isBaby() ? this.homeNestPos : this.nestPos;
    }

    public int getLeashRadius() {
        return BABY_LEASH_RADIUS;
    }

    // Is this position within the leash of home? Always true unless this is a newborn with a birth nest.
    public boolean isWithinLeash(BlockPos pos) {
        BlockPos home = this.isLeashed() ? this.homeNestPos : null;
        if (home == null) {
            return true;
        }
        double radius = this.getLeashRadius();
        return home.distSqr(pos) <= radius * radius;
    }

    public boolean isNightTime() {
        Level level = this.level();
        if (level.dimensionType().hasFixedTime()) {
            return false; // the Nether, the End: no day and night
        }
        long time = level.getDayTime() % 24000L;
        return time >= NIGHT_START && time < NIGHT_END;
    }

    // Must be at home right now: it's night and there's a home to be in, this one is pregnant and
    // waits at the nest, or it is the parent who stays home to feed the little ones. GoHomeGoal brings them home, and they stay there.
    public boolean mustBeHome() {
        BlockPos home = this.getHomePos();
        return home != null && (this.isNightTime() || this.mustWaitAtNest() || this.feedRole == FeedRole.KEEPER);
    }

    // A pregnant Yukkuri waits at the nest while its partner brings the food. With no partner left (it died, or moved
    // away) it has to hunt for itself, slowly (see updateStageAttributes), and only goes home once the litter is due.
    private boolean mustWaitAtNest() {
        return this.pregnant && this.nestPos != null && (this.hasPartnerAtNest || this.gestationTicks <= 0);
    }

    // Stay where you are: it's raining, or it must be at home. The optional trips (foraging, collecting,
    // building) check this.
    public boolean shouldStayHome() {
        return this.isRainyWeather() || this.mustBeHome();
    }

    // At home and hungry, with food in the nest stash it's allowed to eat: leave it to eat instead of
    // being sent back to the nest block
    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean isFeedingAtHome() {
        BlockPos home = this.getHomePos();
        return home != null && this.isHungry() && this.canEatStash()
                && this.distanceToSqr(Vec3.atCenterOf(home)) <= 16.0
                && this.hasEatableStash(home);
    }

    // Wandering mobs avoid picking spots outside the restriction, which keeps a Yukkuri near home
    private void updateRestriction() {
        BlockPos home = this.isLeashed() ? this.homeNestPos : null; // only newborns are kept near home
        if (home == null) {
            if (this.hasRestriction()) {
                this.clearRestriction();
            }
            return;
        }
        int radius = this.getLeashRadius();
        if (!this.hasRestriction() || !home.equals(this.getRestrictCenter())
                || this.getRestrictRadius() != radius) {
            this.restrictTo(home, radius);
        }
    }

    // True while rain is falling in this Yukkuri's area, even if it's standing safely under cover.
    // The optional trips (eating blocks, collecting food, building) check this so they stay put in the rain.
    public boolean isRainyWeather() {
        Level level = this.level();
        return level.isRaining()
                && isRainingAt(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, this.blockPosition()));
    }

    // Breeding rules: needs to be full and share a nest with a partner of a different type
    @Override
    public boolean canFallInLove() {
        return super.canFallInLove() && !this.pregnant && this.isFull() && this.hasNest() && this.hasNestPartner()
                && this.nestHasRoomForLitter();
    }

    // Breeding rules: only its nest partner (a different type), both full, both close to the nest
    @Override
    public boolean canMate(Animal other) {
        if (!super.canMate(other) || !(other instanceof YukkuriEntity partner)) {
            return false;
        }
        return partner.getYukkuriType() != this.getYukkuriType()
                && this.nestPos != null && this.nestPos.equals(partner.nestPos)
                && !this.pregnant && !partner.pregnant
                && this.isFull() && partner.isFull()
                && this.isNearNest() && partner.isNearNest()
                && this.nestHasRoomForLitter();
    }

    // Tell the player why an adult won't accept breeding food, instead of silently ignoring it
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.level().isClientSide() && this.isFood(stack)
                && !this.isBaby() && this.getAge() == 0 && !this.isInLove()) {
            if (!this.hasNest()) {
                this.trySettle(); // look right now, in case a nest or partner is available
            }
            String problem = !this.isFull() ? "message.yukkuricraft.not_full"
                    : !this.hasNest() ? "message.yukkuricraft.no_nest"
                    : !this.hasNestPartner() ? "message.yukkuricraft.no_partner"
                    : !this.nestHasRoomForLitter() ? "message.yukkuricraft.litters_full"
                    : null;
            if (problem != null) {
                player.displayClientMessage(Component.translatable(problem), true);
                return InteractionResult.CONSUME;
            }
        }
        return super.mobInteract(player, hand);
    }

    // What breeds adults and speeds up baby growth. Yukkuri love sweets!
    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.COOKIE) || stack.is(Items.SUGAR);
    }

    // Babies from breeding (or a spawn egg used on an adult) skip finalizeSpawn, so add the hat here
    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        // Used when a baby is made without a pregnancy (a spawn egg used on an adult)
        YukkuriEntity partner = otherParent instanceof YukkuriEntity other ? other : this;
        return this.createBaby(level,
                new Lineage.Parent(this.getUUID(), this.getYukkuriType(), this.getLineage()),
                new Lineage.Parent(partner.getUUID(), partner.getYukkuriType(), partner.getLineage()),
                this.getEyeSet(), partner.getEyeSet(), this.nestPos);
    }

    // How fast the walk animation must be before the hop plays (raise it if they hop while standing still)
    private static final float MOVING_THRESHOLD = 0.02f;

    // Client-side only: which stage's animation file the controller last used
    private String lastAnimationStage = "";

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 5, state -> {
            // Each stage has its own animation file. When the stage changes, make the controller
            // reload the animation from the new file instead of replaying the old one.
            String stage = this.getStage().animation;
            if (!stage.equals(this.lastAnimationStage)) {
                this.lastAnimationStage = stage;
                state.getController().forceAnimationReset();
            }
            // GeckoLib's isMoving() needs a fairly fast walk, so slow babies never counted as moving.
            // A lower threshold on the walk animation speed works for every stage.
            int poopPose = this.entityData.get(POOP_POSE);
            if (poopPose != POSE_NONE) {
                // an upset one does it faster: the same animation, played quicker
                boolean quick = poopPose == POSE_POOP_QUICK || poopPose == POSE_DANCE_QUICK;
                state.getController().setAnimationSpeed(quick ? PoopGoal.QUICK_SPEED : 1.0);
                return state.setAndContinue(poopPose >= POSE_DANCE ? POO_POO_DANCE : POOPING);
            }
            state.getController().setAnimationSpeed(1.0);
            boolean moving = this.walkAnimation.speed() > MOVING_THRESHOLD;
            return state.setAndContinue(moving ? HOP : IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}

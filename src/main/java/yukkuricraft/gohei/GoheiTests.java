package yukkuricraft.gohei;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import yukkuricraft.easy.EasyModifiers;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.food.FoodValue;
import yukkuricraft.food.Taste;
import yukkuricraft.food.YukkuriFoods;
import yukkuricraft.network.GoheiReport;

import java.util.Locale;

// A Tests tab in the gohei's window, for trying the mood, food and tongue features without waiting for them to
// happen. It is only there for players in creative mode (nobody else sees the tab or its buttons), and the buttons
// show only while it is open (in the Full view). Everything is registered here, so removing this class (and the
// call in GoheiItem.registerButtons) removes all of it.
//
// What to try:
//   Gloom      easy drops to 0 and stays low for five minutes. A full Yukkuri then comfort-eats food it can reach.
//   Joy        easy jumps to 100 (it settles back towards its target).
//   Hungry     hunger 5.      Full: hunger 20.
//   Cake       it eats a cake. The action bar shows how it tasted and what the tongue did.
//   Grass      it eats a bit of grass: bitter, so it toughens the tongue (and tastes awful to a spoiled one).
//   Tongue     cycles its tongue: tough (0), picky (50), spoiled (100).
//   Scare      an upsetting shock (an uneasy memory). If it has eaten (feed it Cake first), it poops almost at once,
//              right where it is, and forgets it. It won't do it again for a minute.
//   Clear      forgets its uneasy memories (without pooping).
//   Urge       it needs to poop: it walks off from home, squats, and leaves bean paste. Poop: it does it right now.
//   Dry        an adult's water drops to nothing: it can't poop properly until it has drunk.
//   Dirty      filthy (100): easy suffers.   Clean: spotless.
//   Reroll     new inherited stats, as if it were a new wild one: look at the Lineage tab and the likes.
public final class GoheiTests {
    private static final String TAB = "Tests";
    private static final int TAB_ORDER = 9000; // last
    private static final int FIRST_ORDER = 1000;

    private GoheiTests() {
    }

    public static void register() {
        GoheiSections.register(TAB, TAB_ORDER, GoheiTests::addLines);
        add("t_gloom", "T: Gloom", "Easy to 0 and held low for five minutes", 0,
                (player, y) -> y.shockEasy(-100.0f, EasyModifiers.TEST_GLOOM));
        add("t_joy", "T: Joy", "Easy to 100", 1, (player, y) -> y.shockEasy(100.0f, null));
        add("t_hungry", "T: Hungry", "Hunger to 5", 2, (player, y) -> y.setHungerForTest(5));
        add("t_full", "T: Full", "Hunger to 20 (a full stomach: it can comfort-eat)", 3,
                (player, y) -> y.setHungerForTest(20));
        add("t_cake", "T: Cake", "It eats a cake: sweet, spoils the tongue", 4,
                (player, y) -> feed(player, y, new ItemStack(Items.CAKE), "Cake"));
        add("t_grass", "T: Grass", "It eats grass: bitter, toughens the tongue", 5,
                (player, y) -> feed(player, y, new ItemStack(Items.SHORT_GRASS), "Grass"));
        add("t_tongue", "T: Tongue", "Cycle its tongue: tough, picky, spoiled", 6, (player, y) -> {
            float now = y.getTongueSpoilage();
            y.setTongueSpoilage(now < 25.0f ? 50.0f : now < 75.0f ? 100.0f : 0.0f);
        });
        add("t_clear", "T: Clear", "Forget its uneasy memories (like pooping)", 7, (player, y) -> {
            int cleared = y.clearUneasyMemories();
            player.displayClientMessage(Component.literal("Cleared " + cleared + " uneasy memories"), true);
        });
        add("t_scare", "T: Scare", "An upsetting shock: it poops at once if it has eaten (feed it Cake first)", 8,
                (player, y) -> y.shockEasy(-15.0f, EasyModifiers.ATTACKED));
        add("t_urge", "T: Urge", "It needs to poop now (it walks off to do it)", 9, (player, y) -> y.setBowelForTest(1.2f));
        add("t_poop", "T: Poop", "It poops right now: bean paste, memories forgotten, relief", 10, (player, y) -> y.poop());
        add("t_dry", "T: Dry", "Its water drops to nothing: an adult is constipated until it drinks", 12,
                (player, y) -> y.setHydrationForTest(0.0f));
        add("t_dirty", "T: Dirty", "Filthy: easy suffers until it is clean", 13, (player, y) -> y.setDirt(100.0f));
        add("t_clean", "T: Clean", "Spotless (lick-lick will do this one day)", 14, (player, y) -> y.setDirt(0.0f));
        add("t_reroll", "T: Reroll", "New inherited stats, as a new wild one", 11, (player, y) -> y.rerollLineage());
    }

    private static void add(String id, String label, String tooltip, int index, GoheiButtons.Action action) {
        GoheiButtons.register(id, label, tooltip, FIRST_ORDER + index, TAB,
                (yukkuri, player) -> player.isCreative(), action);
    }

    // The Tests tab: the numbers the buttons change, and how a cake and a bite of grass would taste right now
    private static void addLines(YukkuriEntity y, GoheiReport.Builder b, Player viewer) {
        if (!viewer.isCreative()) {
            return; // an empty tab isn't shown
        }
        b.add("Easy", y.getEasy() + " (heading to " + y.getEasyTarget() + ")").bar(y.getEasy());
        b.add("Hunger", y.getHunger() + "/20").bar(y.getHunger() * 5);
        b.add("Wants food now", y.wantsFood() ? "yes" : "no");
        b.add("Comfort eating", y.canOvereat() ? "yes" : "no");
        b.add("Uneasy memories", String.valueOf(y.uneasyMemoryCount()));
        b.add("Poops from stress", y.isStressedToPoop() ? "yes, now" : "no");
        b.add("Dirt", y.getDirt() + "/100").bar(y.getDirt());
        b.add("Constipated", y.isConstipated() ? "yes: " + y.whyConstipated() : "no");
        b.add("Anti-easiness syndrome", y.isAntiEasy() ? "yes" : "no");
        b.add("Bowel", String.format(Locale.ROOT, "%.1f", y.getBowelUrge()) + " (needs to go at 1.0, can't hold at 1.5)");
        b.add("Tongue", Math.round(y.getTongueSpoilage()) + "/100 (sweets x"
                + String.format(Locale.ROOT, "%.2f", y.getTongueFactor()) + ")").bar(Math.round(y.getTongueSpoilage()));
        b.add("Cake would taste", String.format(Locale.ROOT, "%+.1f",
                Taste.judge(y, YukkuriFoods.of(new ItemStack(Items.CAKE)))));
        b.add("Grass would taste", String.format(Locale.ROOT, "%+.1f",
                Taste.judge(y, YukkuriFoods.of(new ItemStack(Items.SHORT_GRASS)))));
        b.add("", "Try: Gloom, then Full, then drop food nearby. Cake and Grass report on the action bar.");
    }

    // Feeds it one of these, and tells the player how it went (on the action bar)
    private static void feed(ServerPlayer player, YukkuriEntity yukkuri, ItemStack stack, String name) {
        FoodValue food = YukkuriFoods.of(stack);
        float taste = Taste.judge(yukkuri, food);
        float tongueBefore = yukkuri.getTongueSpoilage();
        int hungerBefore = yukkuri.getHunger();
        yukkuri.eat(stack);
        player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                "%s: taste %+.1f, tongue %.0f -> %.0f, hunger %d -> %d",
                name, taste, tongueBefore, yukkuri.getTongueSpoilage(), hungerBefore, yukkuri.getHunger())), true);
    }
}

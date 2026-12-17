package yukkuricraft.gohei;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import yukkuricraft.entity.YukkuriEntity;

// The buttons along the bottom of the gohei's window, besides Follow, Full/Compact and Done (which only change the
// player's own screen). A feature adds one with a single call, and the window, the packet and the checks need no
// change:
//
//   GoheiButtons.register("lick", "Lick-lick", "Give it a lick-lick", 300,
//           (yukkuri, player) -> yukkuri.isAdult(),             // when to show it (leave this out to always show it)
//           (player, yukkuri) -> yukkuri.lickClean(player));    // what the server does when it is pressed
//
// The server checks the player holds a gohei, is near the Yukkuri, and that the button is one it would have shown them,
// then runs the action and sends the report again so the window shows the result. Give a tab name (before the
// condition) to show the button only while that tab is open, as the test buttons do on the Tests tab. Buttons run in ascending order;
// the built-ins use 100 and 200. The id must be unique.
public final class GoheiButtons {
    @FunctionalInterface
    public interface Action {
        void run(ServerPlayer player, YukkuriEntity yukkuri);
    }

    @FunctionalInterface
    public interface Condition {
        boolean test(YukkuriEntity yukkuri, Player player);
    }

    // tab: the report tab the button belongs to, or "" for the row under every tab
    public record Button(String id, String label, String tooltip, int order, String tab, Condition shownWhen,
                         Action action) {
    }

    private static final Map<String, Button> BUTTONS = new LinkedHashMap<>();

    private GoheiButtons() {
    }

    public static void register(String id, String label, String tooltip, int order, Condition shownWhen, Action action) {
        register(id, label, tooltip, order, "", shownWhen, action);
    }

    // A button that shows only while the named tab of the report is open (and only to those the condition allows)
    public static void register(String id, String label, String tooltip, int order, String tab, Condition shownWhen,
                                Action action) {
        if (BUTTONS.containsKey(id)) {
            throw new IllegalArgumentException("Gohei button already registered: " + id);
        }
        BUTTONS.put(id, new Button(id, label, tooltip, order, tab, shownWhen, action));
    }

    public static void register(String id, String label, String tooltip, int order, Action action) {
        register(id, label, tooltip, order, (yukkuri, player) -> true, action);
    }

    // The buttons to show this player for this Yukkuri, in order
    public static List<Button> visibleFor(YukkuriEntity yukkuri, Player player) {
        List<Button> visible = new ArrayList<>();
        for (Button button : BUTTONS.values()) {
            if (button.shownWhen.test(yukkuri, player)) {
                visible.add(button);
            }
        }
        visible.sort(Comparator.comparingInt(Button::order));
        return visible;
    }

    // A player pressed it. False if there is no such button, or it isn't one this Yukkuri would show.
    public static boolean press(String id, ServerPlayer player, YukkuriEntity yukkuri) {
        Button button = BUTTONS.get(id);
        if (button == null || !button.shownWhen.test(yukkuri, player)) {
            return false;
        }
        button.action.run(player, yukkuri);
        return true;
    }
}

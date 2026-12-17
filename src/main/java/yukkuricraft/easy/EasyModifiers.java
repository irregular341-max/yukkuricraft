package yukkuricraft.easy;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Timed events that push a Yukkuri's easy target up or down for a while: "ate a liked food", "was attacked",
// "lost its mate". Each one is defined once, here, and applied with yukkuri.addEasyModifier(EasyModifiers.X).
//
// To add one:
//     public static final Def ATE_SWEET = register("ate_sweet", "Sweet-sweet", 12, 90, false);
// (id, label shown in the gohei, how many points it adds to the target, how many seconds it lasts, and whether it is
// an uneasy memory, which pooping clears). The id is saved, so never rename it once it has shipped.
//
// It adds a flat amount for its whole duration and then stops: the meter's smoothing already makes the change
// gradual, so a modifier that fades too would smooth things twice.
public final class EasyModifiers {
    // What happens when the same modifier is applied again while it is still running
    public enum Stacking {
        REFRESH, // one at a time: it just starts its time over
        STACK,   // another one is added, up to a limit (past it, the time of all of them starts over)
        IGNORE   // the running one is left alone
    }

    // value: points added to the target (negative makes it worse). uneasy: a bad memory that pooping clears.
    public record Def(String id, String label, float value, int seconds, boolean uneasy, Stacking stacking,
                      int maxStacks) {
    }

    private static final Map<String, Def> BY_ID = new LinkedHashMap<>();

    // Eating. Bigger meals feel better (the strength scales with the hunger filled), and it only refreshes, so eating
    // again and again can't pile up. While one is running it doesn't comfort-eat either (see YukkuriEntity.canOvereat).
    public static final Def ATE = register("ate", "Munch-munch", 6, 45, false);

    // Eating something sweet: a bigger lift for longer, scaled by how sweet it was
    public static final Def ATE_SWEET = register("ate_sweet", "Sweet-sweet", 15, 90, false);

    // The relief of pooping (it also forgets its uneasy memories, see YukkuriEntity.poop). Feels better the more it
    // had been carrying around.
    public static final Def RELIEF = register("relief", "Relief", 8, 60, false);

    // How the food tasted to this Yukkuri in particular (see Taste.judge). The value is per point of taste, so the
    // strength is how good (or bad) the taste was. A bad taste is an uneasy memory.
    public static final Def TASTY = register("tasty", "Tasted good", 8, 60, false);
    public static final Def NASTY = register("nasty", "Tasted awful", -8, 60, true);

    // For the gohei's test buttons (see GoheiTests): a long, deep gloom, so low easy lasts long enough to test with.
    // It isn't an uneasy memory, so it doesn't send the Yukkuri off to poop (use the Scare button for that).
    public static final Def TEST_GLOOM = register("test_gloom", "Test gloom", -60, 300, false);

    // Something with a body attacked it (starving and the rain don't count: they are conditions already)
    public static final Def ATTACKED = register("attacked", "Was attacked", -10, 60, true);

    // Its mate died
    public static final Def LOST_MATE = register("lost_mate", "Lost its mate", -15, 300, true);

    private EasyModifiers() {
    }

    // A modifier that refreshes when applied again
    public static Def register(String id, String label, float value, int seconds, boolean uneasy) {
        return register(id, label, value, seconds, uneasy, Stacking.REFRESH, 1);
    }

    public static Def register(String id, String label, float value, int seconds, boolean uneasy,
                               Stacking stacking, int maxStacks) {
        Def def = new Def(id, label, value, seconds, uneasy, stacking, Math.max(1, maxStacks));
        BY_ID.put(id, def);
        return def;
    }

    @Nullable
    public static Def byId(String id) {
        return BY_ID.get(id);
    }

    public static Collection<Def> all() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }
}

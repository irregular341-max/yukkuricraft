package yukkuricraft.gohei;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// What clicking with the gohei does. Each behaviour is a small rule; the gohei asks the rules for that kind of click
// in order, and the first one that handles it wins. A feature claims a click with one call:
//
//   GoheiInteractions.register(GoheiInteractions.Kind.USE_ON_BLOCK, 50, click -> {
//       if (!isPlazaMarker(click.player().level(), click.pos())) {
//           return false;                      // not mine: let the next rule have it
//       }
//       showPlaza(click.player(), click.pos());
//       return true;                           // handled
//   });
//
// Rules run on the server only. Lower order runs first; the built-ins use 100, 200... and the area scan, which
// takes any block click nobody else wants, uses 900. See GoheiItem for the built-in rules.
public final class GoheiInteractions {
    public enum Kind {
        USE_ON_ENTITY,   // right-click a mob (entity is set)
        ATTACK_ENTITY,   // left-click a mob (entity is set)
        USE_ON_BLOCK,    // right-click a block (pos is set)
        USE_IN_AIR       // right-click at nothing
    }

    // entity is set for the two entity kinds, pos for USE_ON_BLOCK
    public record Click(Kind kind, ServerPlayer player, ItemStack stack, boolean sneaking,
                        @Nullable Entity entity, @Nullable BlockPos pos) {
    }

    @FunctionalInterface
    public interface Interaction {
        boolean handle(Click click); // true if it dealt with the click
    }

    private record Rule(int order, Interaction interaction) {
    }

    private static final Map<Kind, List<Rule>> RULES = new EnumMap<>(Kind.class);

    private GoheiInteractions() {
    }

    public static void register(Kind kind, int order, Interaction interaction) {
        List<Rule> rules = RULES.computeIfAbsent(kind, k -> new ArrayList<>());
        rules.add(new Rule(order, interaction));
        rules.sort(Comparator.comparingInt(Rule::order));
    }

    // True if some rule handled it
    public static boolean dispatch(Click click) {
        for (Rule rule : RULES.getOrDefault(click.kind(), List.of())) {
            if (rule.interaction.handle(click)) {
                return true;
            }
        }
        return false;
    }
}

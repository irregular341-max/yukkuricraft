package yukkuricraft.easy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.lineage.LineageStats;

import java.util.ArrayList;
import java.util.List;

// How easy a Yukkuri is taking it, 0 to 100. Taking it easy is its purpose.
//
//   target  = lineage baseline + every condition term (EasyConditions) + every running modifier (EasyModifiers)
//   easy    moves part of the way to the target once a second: it rises slowly and falls fast, so bad things hit
//           at once and calm comes back gradually. Spamming food can't spike it. The two rates are inherited
//           (LineageStats.EASY_RISE_RATE and EASY_FALL_RATE).
//   shocks  (shock) hit easy directly, and can leave a lingering modifier behind too.
//
// Other features don't touch this class: they call the helpers on YukkuriEntity (addEasyModifier, shockEasy,
// clearUneasyMemories), which keep the client's copy up to date, and read yukkuri.getEasy().
public final class EasyMeter {
    public static final int UPDATE_TICKS = 20; // it is worked out once a second
    public static final float MAX = 100.0f;

    // One line of what makes up the target, for the gohei
    public record Term(String label, float points) {
    }

    private static final class Active {
        private final EasyModifiers.Def def;
        private final float value;
        private int seconds;

        private Active(EasyModifiers.Def def, float value, int seconds) {
            this.def = def;
            this.value = value;
            this.seconds = seconds;
        }
    }

    private float easy;
    private float target;
    private boolean started;          // false until it has first worked out where it is heading
    private final List<Active> active = new ArrayList<>();
    private List<Term> terms = List.of();

    // Runs once a second on the server
    public void tick(YukkuriEntity mob) {
        for (int i = active.size() - 1; i >= 0; i--) {
            Active modifier = active.get(i);
            modifier.seconds--;
            if (modifier.seconds <= 0) {
                active.remove(i);
            }
        }

        float base = mob.getStat(LineageStats.EASY_BASELINE);
        float total = base;
        List<Term> found = new ArrayList<>();
        for (EasyConditions.Condition condition : EasyConditions.all()) {
            float points = (float) condition.points().applyAsDouble(mob);
            if (points != 0.0f) {
                found.add(new Term(condition.label(), points));
                total += points;
            }
        }
        for (Active modifier : active) {
            found.add(new Term(modifier.def.label(), modifier.value));
            total += modifier.value;
        }
        this.terms = List.copyOf(found);
        this.target = Math.clamp(total, 0.0f, MAX);

        if (!started) {
            this.easy = this.target; // a new Yukkuri starts settled
            this.started = true;
            return;
        }
        float rate = this.target > this.easy
                ? mob.getStat(LineageStats.EASY_RISE_RATE) : mob.getStat(LineageStats.EASY_FALL_RATE);
        this.easy += (this.target - this.easy) * rate;
        if (Math.abs(this.target - this.easy) < 0.05f) {
            this.easy = this.target; // close enough: stop creeping towards it forever
        }
        this.easy = Math.clamp(this.easy, 0.0f, MAX);
    }

    // Starts the modifier, following its stacking rule. valueScale changes how strong it is this time (a liked food
    // might give 1.5).
    public void apply(EasyModifiers.Def def, float valueScale) {
        List<Active> same = new ArrayList<>();
        for (Active modifier : active) {
            if (modifier.def == def) {
                same.add(modifier);
            }
        }
        if (!same.isEmpty()) {
            switch (def.stacking()) {
                case IGNORE -> {
                    return;
                }
                case REFRESH -> {
                    active.removeAll(same);
                }
                case STACK -> {
                    if (same.size() >= def.maxStacks()) {
                        for (Active modifier : same) {
                            modifier.seconds = def.seconds();
                        }
                        return;
                    }
                }
            }
        }
        active.add(new Active(def, def.value() * valueScale, def.seconds()));
    }

    // A shock: easy drops (or jumps) at once, and the lingering modifier, if there is one, keeps the target down
    public void shock(float amount, @Nullable EasyModifiers.Def lingering) {
        this.easy = Math.clamp(this.easy + amount, 0.0f, MAX);
        this.started = true;
        if (lingering != null) {
            this.apply(lingering, 1.0f);
        }
    }

    // Forgets every uneasy memory (what pooping does). Returns how many there were.
    public int clearUneasy() {
        int before = active.size();
        active.removeIf(modifier -> modifier.def.uneasy());
        return before - active.size();
    }

    // Is this modifier running right now?
    public boolean isRunning(EasyModifiers.Def def) {
        for (Active modifier : active) {
            if (modifier.def == def) {
                return true;
            }
        }
        return false;
    }

    // How heavy its uneasy memories are altogether: the size of each one's push on the target, added up
    public float uneasyWeight() {
        float weight = 0.0f;
        for (Active modifier : active) {
            if (modifier.def.uneasy()) {
                weight += Math.abs(modifier.value);
            }
        }
        return weight;
    }

    public int uneasyCount() {
        int count = 0;
        for (Active modifier : active) {
            if (modifier.def.uneasy()) {
                count++;
            }
        }
        return count;
    }

    public float easy() {
        return this.easy;
    }

    public float target() {
        return this.target;
    }

    // What the target is made of, as of the last update (conditions first, then modifiers)
    public List<Term> terms() {
        return this.terms;
    }

    // The term pulling the target down the most, or null if nothing is
    @Nullable
    public Term worstTerm() {
        Term worst = null;
        for (Term term : this.terms) {
            if (term.points() < 0.0f && (worst == null || term.points() < worst.points())) {
                worst = term;
            }
        }
        return worst;
    }

    // ---- Saving: the value and the running modifiers. The target is worked out again after loading. ----

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Value", this.easy);
        ListTag list = new ListTag();
        for (Active modifier : active) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Id", modifier.def.id());
            entry.putFloat("Value", modifier.value);
            entry.putInt("Seconds", modifier.seconds);
            list.add(entry);
        }
        tag.put("Modifiers", list);
        return tag;
    }

    public void load(CompoundTag tag) {
        this.easy = Math.clamp(tag.getFloat("Value"), 0.0f, MAX);
        this.target = this.easy;
        this.started = true;
        this.active.clear();
        ListTag list = tag.getList("Modifiers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            EasyModifiers.Def def = EasyModifiers.byId(entry.getString("Id"));
            if (def != null) { // one that no longer exists is dropped
                this.active.add(new Active(def, entry.getFloat("Value"), entry.getInt("Seconds")));
            }
        }
    }
}

package yukkuricraft.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// What the gohei reads out, as tabs of lines. The server builds it, the player's game shows it (GoheiReportScreen).
//  - level: how the line is coloured (a warning or a problem stands out, and shows even in the compact view)
//  - pos: a place the player can be pointed to
//  - bar: 0-100 draws a bar under the line, -1 for none
//  - compact: part of the short summary
// entityId is the Yukkuri the report is about, or -1 for a nest.
public record GoheiReport(String title, int entityId, List<Tab> tabs, List<Button> buttons, String theme) {
    public static final int NORMAL = 0;
    public static final int WARN = 1;
    public static final int BAD = 2;
    public static final int GOOD = 3;

    public record Line(String label, String value, int level, Optional<BlockPos> pos, int bar, boolean compact) {
        static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::label,
                ByteBufCodecs.STRING_UTF8, Line::value,
                ByteBufCodecs.VAR_INT, Line::level,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Line::pos,
                ByteBufCodecs.VAR_INT, Line::bar,
                ByteBufCodecs.BOOL, Line::compact,
                Line::new);
    }

    public record Tab(String name, List<Line> lines) {
        static final StreamCodec<ByteBuf, Tab> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Tab::name,
                Line.CODEC.apply(ByteBufCodecs.list()), Tab::lines,
                Tab::new);
    }

    // A button the window shows under the report (see GoheiButtons): pressing it sends the id back to the server.
    // A button with a tab name is shown only while that tab is open (an empty one is always shown).
    public record Button(String id, String label, String tooltip, String tab) {
        static final StreamCodec<ByteBuf, Button> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Button::id,
                ByteBufCodecs.STRING_UTF8, Button::label,
                ByteBufCodecs.STRING_UTF8, Button::tooltip,
                ByteBufCodecs.STRING_UTF8, Button::tab,
                Button::new);
    }

    public static final StreamCodec<ByteBuf, GoheiReport> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, GoheiReport::title,
            ByteBufCodecs.VAR_INT, GoheiReport::entityId,
            Tab.CODEC.apply(ByteBufCodecs.list()), GoheiReport::tabs,
            Button.CODEC.apply(ByteBufCodecs.list()), GoheiReport::buttons,
            ByteBufCodecs.STRING_UTF8, GoheiReport::theme,
            GoheiReport::new);

    // theme: the id of the GoheiTheme the window is drawn in (the gohei's own setting)
    public static Builder builder(String title, int entityId, String theme) {
        return new Builder(title, entityId, theme);
    }

    @SuppressWarnings("UnusedReturnValue") // the chained calls are optional
    public static final class Builder {
        private final String title;
        private final int entityId;
        private final String theme;
        private final List<Button> buttons = new ArrayList<>();
        private final List<String> names = new ArrayList<>();
        private final List<List<Entry>> groups = new ArrayList<>();
        private List<Entry> current;

        private Builder(String title, int entityId, String theme) {
            this.title = title;
            this.entityId = entityId;
            this.theme = theme;
        }

        // Starts a tab: the lines added next go in it
        // (a tab opened again by a later section keeps what is already in it)
        public Builder tab(String name) {
            int existing = names.indexOf(name);
            if (existing >= 0) {
                current = groups.get(existing);
                return this;
            }
            current = new ArrayList<>();
            names.add(name);
            groups.add(current);
            return this;
        }

        public Builder button(String id, String label, String tooltip) {
            return button(id, label, tooltip, "");
        }

        // A button that only shows while the named tab is open
        public Builder button(String id, String label, String tooltip, String tab) {
            buttons.add(new Button(id, label, tooltip, tab));
            return this;
        }

        public Entry add(String label, String value) {
            Entry entry = new Entry(label, value);
            current.add(entry);
            return entry;
        }

        // "Label: value" text, split into its two parts (text with no short label is all value)
        public Entry parse(String text) {
            int colon = text.indexOf(": ");
            return colon > 0 && colon <= 22 ? add(text.substring(0, colon), text.substring(colon + 2)) : add("", text);
        }

        public GoheiReport build() {
            List<Tab> tabs = new ArrayList<>();
            for (int i = 0; i < names.size(); i++) {
                if (!groups.get(i).isEmpty()) {
                    tabs.add(new Tab(names.get(i), groups.get(i).stream().map(Entry::toLine).toList()));
                }
            }
            return new GoheiReport(title, entityId, tabs, buttons, theme);
        }
    }

    @SuppressWarnings("UnusedReturnValue") // the chained calls are optional
    public static final class Entry {
        private final String label;
        private final String value;
        private int level = NORMAL;
        private BlockPos pos;
        private int bar = -1;
        private boolean compact;

        private Entry(String label, String value) {
            this.label = label;
            this.value = value;
        }

        public Entry level(int level) {
            this.level = level;
            return this;
        }

        public Entry warn() {
            return level(WARN);
        }

        public Entry bad() {
            return level(BAD);
        }

        public Entry good() {
            return level(GOOD);
        }

        public Entry at(BlockPos pos) {
            this.pos = pos == null ? null : pos.immutable();
            return this;
        }

        public Entry bar(int percent) {
            this.bar = Math.clamp(percent, 0, 100);
            return this;
        }

        public Entry compact() {
            this.compact = true;
            return this;
        }

        private Line toLine() {
            return new Line(label, value, level, Optional.ofNullable(pos), bar, compact);
        }
    }
}

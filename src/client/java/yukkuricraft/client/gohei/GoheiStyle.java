package yukkuricraft.client.gohei;

import yukkuricraft.gohei.GoheiTheme;

import java.util.EnumMap;
import java.util.Map;

// The colours the gohei's window is drawn in, one set per GoheiTheme (ARGB), and whether its text has a drop shadow. A theme with no entry here is drawn
// as Marisa, so a new one can be added to GoheiTheme first and coloured afterwards.
public record GoheiStyle(int panel, int border, int title, int label, int text, int warn, int bad, int good,
                         int locate, int locateHover, int scrollBar, int barBack, int barFull, int barMid, int barLow,
                         int dim, boolean shadow) {
    private static final GoheiStyle MARISA = new GoheiStyle(
            0xFF000000,   // panel: jet black
            0xFFFFD700,   // border: gold
            0xFFFFD700,   // title
            0xFFFFC82E,   // label
            0xFFFFFFFF,   // text
            0xFFFFFF55,   // warning
            0xFFFF5555,   // problem
            0xFF55FF55,   // good
            0xFF55FFFF,   // [Locate]
            0xFFFFFF55,   // [Locate] under the mouse
            0xFFFFD700,   // scroll bar
            0xFF303030,   // bar background
            0xFF50C050,   // bar: full
            0xFFD0B040,   // bar: half
            0xFFD04040,   // bar: low
            0xFFAAAAAA,   // quiet text
            true);        // light text on black reads well with a shadow

    private static final GoheiStyle REIMU = new GoheiStyle(
            0xF0FFFFFF,   // panel: white
            0xFFC8202A,   // border: red
            0xFFB01820,
            0xFFB01820,
            0xFF202020,   // dark text, it is on white
            0xFFB86800,   // warning: dark orange (yellow can't be read on white)
            0xFFC01010,
            0xFF1E8A1E,
            0xFF0A6AB0,
            0xFFC8202A,
            0xFFC8202A,
            0xFFDDDDDD,
            0xFF2E9E3E,
            0xFFD08A00,
            0xFFD02828,
            0xFF666666,
            false);       // dark text on white is clearer without one

    private static final Map<GoheiTheme, GoheiStyle> STYLES = new EnumMap<>(GoheiTheme.class);

    static {
        STYLES.put(GoheiTheme.MARISA, MARISA);
        STYLES.put(GoheiTheme.REIMU, REIMU);
    }

    public static GoheiStyle of(GoheiTheme theme) {
        return STYLES.getOrDefault(theme, MARISA);
    }

    // Colour for a line's level (see GoheiReport: normal, warn, bad, good)
    public int levelColor(int level) {
        return switch (level) {
            case 1 -> warn;
            case 2 -> bad;
            case 3 -> good;
            default -> text;
        };
    }
}

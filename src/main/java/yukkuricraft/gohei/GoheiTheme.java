package yukkuricraft.gohei;

import org.jetbrains.annotations.Nullable;

// The colour scheme of the gohei's window. The gohei remembers which one it uses (the Theme button in the window
// changes it). Each is named after a Yukkuri. To add one when a new Yukkuri comes:
//   1. add it here (the id is what is saved on the gohei), and
//   2. give it its colours in the client's GoheiStyle (it falls back to Marisa until you do).
public enum GoheiTheme {
    MARISA("marisa", "Marisa"),   // gold on black: the default
    REIMU("reimu", "Reimu");      // a red border on white

    private final String id;
    private final String displayName;

    GoheiTheme(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public GoheiTheme next() {
        GoheiTheme[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    // An unknown or missing id (an old gohei, a theme taken out) is Marisa
    public static GoheiTheme byId(@Nullable String id) {
        for (GoheiTheme theme : values()) {
            if (theme.id.equals(id)) {
                return theme;
            }
        }
        return MARISA;
    }
}

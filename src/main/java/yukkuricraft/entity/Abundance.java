package yukkuricraft.entity;

// How much food a Yukkuri thinks a place has. Yukkuri have no sense of moderation: they count the biggest pile of any
// ONE kind of food there, and anything over three of a kind is "lots", while nine or more is "lots and lots".
public enum Abundance {
    NONE("nothing"),
    SOME("a little"),
    LOTS("lots"),
    LOTS_AND_LOTS("lots and lots");

    public static final int LOTS_OVER = 3;        // more than this of one food is "lots"
    public static final int LOTS_AND_LOTS_AT = 9; // this many or more of one food is "lots and lots"

    private final String label;

    Abundance(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Abundance of(int count) {
        if (count <= 0) {
            return NONE;
        }
        if (count >= LOTS_AND_LOTS_AT) {
            return LOTS_AND_LOTS;
        }
        return count > LOTS_OVER ? LOTS : SOME;
    }
}

package yukkuricraft.gohei;

// What a gohei's path display shows. Sneak + right-click in the air with the gohei to go to the next one.
public enum TraceMode {
    ALL("everything"),
    ROUTE("the route it's following only"),
    WAYPOINTS("waypoints only"),
    HUNTING_GROUNDS("Mr. Hunting Grounds only"),
    DEAD_ENDS("dead ends only");

    private final String label;

    TraceMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public TraceMode next() {
        TraceMode[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }

    public static TraceMode byOrdinal(int ordinal) {
        TraceMode[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : ALL;
    }

    public boolean showsRoute() {
        return this == ALL || this == ROUTE;
    }

    // The nest, its easy place and the birth nest
    public boolean showsHomes() {
        return this == ALL;
    }

    public boolean showsHuntingGrounds() {
        return this == ALL || this == HUNTING_GROUNDS;
    }

    public boolean showsWaypoints() {
        return this == ALL || this == WAYPOINTS;
    }

    // The waypoints labelled dead ends (orange columns)
    public boolean showsDeadEnds() {
        return this == ALL || this == WAYPOINTS || this == DEAD_ENDS;
    }
}

package yukkuricraft.gohei;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import yukkuricraft.entity.YukkuriEntity;
import yukkuricraft.network.GoheiReport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// The gohei's report is made of sections, each added by one small piece of code. A new feature adds its own
// section and the gohei shows it, with no change to the report code or the window.
//
// To show a new feature (say, the easy meter):
//   1. Give the feature the getters it needs (the Yukkuri's fields are private).
//   2. Register a section once at startup, in YukkuriEntity.registerGoheiSections or in the feature's own class:
//        GoheiSections.register("Mood", 250, (yukkuri, b, viewer) -> {
//            b.add("Easy", yukkuri.getEasy() + "/100").bar(yukkuri.getEasy()).level(...).compact();
//        });
//      The first argument is the tab (sections with the same tab name share it), the second where it goes
//      (tabs and sections run in ascending order; the built-ins use 100, 200, 300...). Lines marked .compact()
//      appear in the short summary, and any .warn() or .bad() line appears there too.
//   3. A line that points at a place gets a [Locate] link with .at(pos). A bar is .bar(0-100).
//
// Nests have their own sections, for what the nest report (sneak + right-click a nest) shows: registerNest.
public final class GoheiSections {
    // Adds this section's lines to the report for one Yukkuri. The tab is already open.
    @FunctionalInterface
    public interface Section {
        void add(YukkuriEntity yukkuri, GoheiReport.Builder report, Player viewer);
    }

    // The same for a nest
    @FunctionalInterface
    public interface NestSection {
        void add(ServerLevel level, BlockPos nest, GoheiReport.Builder report, Player viewer);
    }

    private record Entry<T>(String tab, int order, T section) {
    }

    private static final List<Entry<Section>> SECTIONS = new ArrayList<>();
    private static final List<Entry<NestSection>> NEST_SECTIONS = new ArrayList<>();

    private GoheiSections() {
    }

    public static void register(String tab, int order, Section section) {
        SECTIONS.add(new Entry<>(tab, order, section));
        SECTIONS.sort(Comparator.comparingInt(Entry::order));
    }

    public static void registerNest(String tab, int order, NestSection section) {
        NEST_SECTIONS.add(new Entry<>(tab, order, section));
        NEST_SECTIONS.sort(Comparator.comparingInt(Entry::order));
    }

    // Runs every section, in order, into the report (a section never has to know about the others)
    public static void build(YukkuriEntity yukkuri, GoheiReport.Builder report, Player viewer) {
        for (Entry<Section> entry : SECTIONS) {
            report.tab(entry.tab);
            entry.section.add(yukkuri, report, viewer);
        }
    }

    public static void buildNest(ServerLevel level, BlockPos nest, GoheiReport.Builder report, Player viewer) {
        for (Entry<NestSection> entry : NEST_SECTIONS) {
            report.tab(entry.tab);
            entry.section.add(level, nest, report, viewer);
        }
    }
}

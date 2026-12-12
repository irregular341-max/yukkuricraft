package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

// A Yukkuri's memory of the ground it has walked: a graph of waypoints (landmarks a few blocks apart) joined by
// links that it really walked along. To get somewhere it knows, it finds the shortest chain of waypoints and
// walks waypoint to waypoint, finding its own way between them. It doesn't retrace its footsteps: where two
// of its walks passed near the same place the waypoints merged, so the graph is full of shortcuts.
public final class WaypointMap {
    public static final class Node {
        public final BlockPos pos;
        public final Set<Node> links = new HashSet<>();
        public final Set<Node> tunnels = new HashSet<>(); // the links that are tunnels it dug (they pass through walls, so they have no clear line)
        public long lastUsed;
        public int failures;   // times the Yukkuri couldn't get to it; too many and it's forgotten
        public int avoidUntil; // after a failure it's skipped until this tick (the owner's tick count)
        public boolean anchor;         // a hunting ground sits here: it is never merged away or forgotten
        public long deadEndSince = -1; // game time it was labelled a dead end (exploring on from here got nowhere), or -1

        // Exploring from here found nothing reachable. The label wears off after `expiry` ticks, since the way
        // on may have been opened up since.
        public boolean isDeadEnd(long now, long expiry) {
            return deadEndSince >= 0 && now - deadEndSince < expiry;
        }

        private Node(BlockPos pos, long lastUsed) {
            this.pos = pos;
            this.lastUsed = lastUsed;
        }
    }

    private static final int MAX_NODES = 200;
    public static final double MERGE_RADIUS_SQR = 25.0; // a new waypoint within 5 blocks of an old one reuses it

    private static final long STALE_TICKS = 72000;  // a dangling waypoint unused for 3 days is forgotten
    private static final long ORPHAN_TICKS = 12000; // one with no links at all goes after half a day

    private final List<Node> nodes = new ArrayList<>();

    // What compact() did. `replaced` maps each waypoint that went away to the one it was merged into (null if it was
    // simply forgotten), so the owner can fix any reference it still holds.
    public record Result(int merged, int dropped, Map<Node, Node> replaced) {
        @Nullable
        public Node resolve(@Nullable Node node) {
            Node current = node;
            while (current != null && replaced.containsKey(current)) {
                current = replaced.get(current);
            }
            return current;
        }
    }

    public int size() {
        return nodes.size();
    }

    // Every waypoint, for display (read-only)
    public List<Node> getNodes() {
        return java.util.Collections.unmodifiableList(nodes);
    }

    public boolean isEmpty() {
        return nodes.isEmpty();
    }

    public void clear() {
        nodes.clear();
    }

    // Labels a waypoint a dead end: it couldn't explore any further from here
    public void markDeadEnd(Node node, long now) {
        node.deadEndSince = now;
    }

    public int countDeadEnds(long now, long expiry) {
        int count = 0;
        for (Node node : nodes) {
            if (node.isDeadEnd(now, expiry)) {
                count++;
            }
        }
        return count;
    }

    @Nullable
    public Node nearest(BlockPos pos, double maxDistanceSqr) {
        Node best = null;
        double bestDistance = maxDistanceSqr;
        for (Node node : nodes) {
            double distance = node.pos.distSqr(pos);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = node;
            }
        }
        return best;
    }

    // The closest few waypoints within range, nearest first, leaving out any that are being avoided
    public List<Node> nearby(BlockPos pos, double maxDistanceSqr, int limit, int nowTick) {
        List<Node> result = new ArrayList<>();
        for (Node node : nodes) {
            if (node.pos.distSqr(pos) <= maxDistanceSqr && node.avoidUntil <= nowTick) {
                result.add(node);
            }
        }
        result.sort(Comparator.comparingDouble(node -> node.pos.distSqr(pos)));
        return result.size() > limit ? new ArrayList<>(result.subList(0, limit)) : result;
    }

    // Reuses a waypoint that's already close by AND is really the same place, or makes a new one.
    // `sameSpot` is what makes mazes work: two waypoints on either side of a wall are close together but
    // aren't the same place, so they must not be merged.
    public Node addOrMerge(BlockPos pos, long now, BiPredicate<BlockPos, BlockPos> sameSpot) {
        for (Node candidate : nearby(pos, MERGE_RADIUS_SQR, 4, Integer.MAX_VALUE)) {
            if (sameSpot.test(candidate.pos, pos)) {
                candidate.lastUsed = now;
                return candidate;
            }
        }
        return add(pos, now);
    }

    public Node add(BlockPos pos, long now) {
        Node node = new Node(pos.immutable(), now);
        nodes.add(node);
        return node;
    }

    public void link(Node a, Node b) {
        if (a != b) {
            a.links.add(b);
            b.links.add(a);
        }
    }

    // Cuts the link between two waypoints (it turned out not to be walkable) without forgetting either of them
    public void unlink(Node a, Node b) {
        a.links.remove(b);
        b.links.remove(a);
        a.tunnels.remove(b);
        b.tunnels.remove(a);
    }

    // A link along a tunnel it dug: it runs through the ground, so unlike other links it needn't have a clear line
    public void linkTunnel(Node a, Node b) {
        if (a != b) {
            link(a, b);
            a.tunnels.add(b);
            b.tunnels.add(a);
        }
    }

    public int tunnelCount() {
        int count = 0;
        for (Node node : nodes) {
            count += node.tunnels.size();
        }
        return count / 2;
    }

    // The distance along a chain of waypoints
    public static double length(List<BlockPos> path) {
        double total = 0.0;
        for (int i = 1; i < path.size(); i++) {
            total += Math.sqrt(path.get(i - 1).distSqr(path.get(i)));
        }
        return total;
    }

    // Two waypoints that are close together as the crow flies but a long way apart by the paths it knows (a wall or
    // a bank of earth between them) and could be joined by a short tunnel
    public record Shortcut(Node a, Node b, double saving) {
    }

    private static final double UNCONNECTED_SAVING = 64.0; // two separate maps joined up is worth at least this much

    // Looks at waypoints near `around` that were used lately and aren't linked, and works out how much walking a
    // direct link would save: the way round (by waypoints) minus the straight line. Tests at most `tests` pairs
    // (the closest first), and returns the `limit` that save at least `minSaving` blocks, best first.
    public List<Shortcut> findShortcuts(BlockPos around, double radiusSqr, double minGapSqr, double maxGapSqr,
                                        int nowTick, long now, long recentTicks, double minSaving, int tests, int limit) {
        List<Node> near = new ArrayList<>();
        for (Node node : nodes) {
            if (node.pos.distSqr(around) <= radiusSqr && now - node.lastUsed < recentTicks) {
                near.add(node);
            }
        }
        record Pair(Node a, Node b, double gap) {
        }
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < near.size(); i++) {
            for (int j = i + 1; j < near.size(); j++) {
                double gap = near.get(i).pos.distSqr(near.get(j).pos);
                if (gap >= minGapSqr && gap <= maxGapSqr && !near.get(i).links.contains(near.get(j))) {
                    pairs.add(new Pair(near.get(i), near.get(j), gap));
                }
            }
        }
        pairs.sort(Comparator.comparingDouble(Pair::gap));
        List<Shortcut> found = new ArrayList<>();
        for (int i = 0; i < pairs.size() && i < tests; i++) {
            Pair pair = pairs.get(i);
            List<BlockPos> way = route(pair.a(), pair.b(), nowTick);
            double saving = way == null ? UNCONNECTED_SAVING : length(way) - Math.sqrt(pair.gap());
            if (saving >= minSaving) {
                found.add(new Shortcut(pair.a(), pair.b(), saving));
            }
        }
        found.sort(Comparator.comparingDouble(Shortcut::saving).reversed());
        return found.size() > limit ? new ArrayList<>(found.subList(0, limit)) : found;
    }

    public void remove(Node node) {
        nodes.remove(node);
        for (Node other : node.links) {
            other.links.remove(node);
            other.tunnels.remove(node);
        }
        node.links.clear();
        node.tunnels.clear();
    }

    // Forgets the least recently used waypoints once there are too many, never the ones near `keep`
    public void prune(BlockPos... keep) {
        while (nodes.size() > MAX_NODES) {
            Node oldest = null;
            for (Node node : nodes) {
                if (!isProtected(node, keep) && (oldest == null || node.lastUsed < oldest.lastUsed)) {
                    oldest = node;
                }
            }
            if (oldest == null) {
                return;
            }
            remove(oldest);
        }
    }

    private static boolean isProtected(Node node, BlockPos[] keep) {
        if (node.anchor) {
            return true;
        }
        for (BlockPos spot : keep) {
            if (spot != null && node.pos.distSqr(spot) <= MERGE_RADIUS_SQR) {
                return true;
            }
        }
        return false;
    }

    // Tidies the graph so route planning stays cheap as the map grows:
    //  - forgets waypoints nobody has used for ages, but only dangling ones (a dead-end branch or a lone waypoint),
    //    never one in the middle of a route, so the map can't be cut in two
    //  - merges waypoints that are really the same place (close together with nothing in between), joining their links
    //  - lets old dead-end labels lapse
    // Waypoints near `keep` (home, nest, hunting grounds, where it is now) are never forgotten.
    // `mergeTests` caps how many pairs are checked, so a tidy-up never takes long.
    public Result compact(long now, long deadEndExpiry, BiPredicate<BlockPos, BlockPos> sameSpot, int mergeTests,
                          BlockPos... keep) {
        Map<Node, Node> replaced = new HashMap<>();
        int dropped = 0;
        int merged = 0;

        for (Node node : new ArrayList<>(nodes)) {
            if (node.deadEndSince >= 0 && now - node.deadEndSince >= deadEndExpiry) {
                node.deadEndSince = -1;
            }
            long idle = now - node.lastUsed;
            boolean stale = (node.links.size() <= 1 && idle > STALE_TICKS)
                    || (node.links.isEmpty() && idle > ORPHAN_TICKS);
            if (stale && !isProtected(node, keep)) {
                remove(node);
                replaced.put(node, null);
                dropped++;
            }
        }

        List<Node> snapshot = new ArrayList<>(nodes);
        Set<Node> gone = new HashSet<>();
        int tests = 0;
        for (int i = 0; i < snapshot.size() && tests < mergeTests; i++) {
            Node a = snapshot.get(i);
            if (gone.contains(a)) {
                continue;
            }
            for (int j = i + 1; j < snapshot.size() && tests < mergeTests; j++) {
                Node b = snapshot.get(j);
                if (gone.contains(b) || a.pos.distSqr(b.pos) > MERGE_RADIUS_SQR || (a.anchor && b.anchor)) {
                    continue; // two hunting grounds are never merged into one
                }
                tests++;
                if (!sameSpot.test(a.pos, b.pos)) {
                    continue;
                }
                boolean keepA = a.anchor != b.anchor ? a.anchor
                        : isProtected(a, keep) == isProtected(b, keep)
                        ? a.lastUsed >= b.lastUsed : isProtected(a, keep);
                Node survivor = keepA ? a : b;
                Node other = keepA ? b : a;
                absorb(survivor, other);
                remove(other);
                gone.add(other);
                replaced.put(other, survivor);
                merged++;
                if (other == a) {
                    break; // a is gone, move on to the next waypoint
                }
            }
        }
        return new Result(merged, dropped, replaced);
    }

    // Folds `other` into `survivor`: its links, and the freshest of what it knew
    private void absorb(Node survivor, Node other) {
        for (Node linked : new ArrayList<>(other.links)) {
            if (linked != survivor) {
                if (other.tunnels.contains(linked)) {
                    linkTunnel(survivor, linked);
                } else {
                    link(survivor, linked);
                }
            }
        }
        survivor.anchor |= other.anchor;
        survivor.lastUsed = Math.max(survivor.lastUsed, other.lastUsed);
        survivor.failures = Math.min(survivor.failures, other.failures);
        survivor.avoidUntil = Math.min(survivor.avoidUntil, other.avoidUntil);
        survivor.deadEndSince = (survivor.deadEndSince >= 0 && other.deadEndSince >= 0)
                ? Math.max(survivor.deadEndSince, other.deadEndSince) : -1; // only a dead end if both agree
    }

    // The chain of waypoints with the fewest waypoints between the two, or null if they aren't connected. It searches
    // from both ends at once, a ring of waypoints at a time (smaller side first), checking every connection, until
    // the two searches meet in the middle. Waypoints that failed recently are skipped, unless they are an end.
    @Nullable
    public List<BlockPos> route(Node from, Node to, int nowTick) {
        if (from == to) {
            return new ArrayList<>(List.of(from.pos));
        }
        Map<Node, Node> fromParent = new HashMap<>();
        Map<Node, Node> toParent = new HashMap<>();
        Map<Node, Integer> fromDepth = new HashMap<>();
        Map<Node, Integer> toDepth = new HashMap<>();
        fromParent.put(from, null);
        toParent.put(to, null);
        fromDepth.put(from, 0);
        toDepth.put(to, 0);
        List<Node> fromFront = new ArrayList<>(List.of(from));
        List<Node> toFront = new ArrayList<>(List.of(to));

        while (!fromFront.isEmpty() && !toFront.isEmpty()) {
            boolean forward = fromFront.size() <= toFront.size();
            List<Node> front = forward ? fromFront : toFront;
            Map<Node, Node> parent = forward ? fromParent : toParent;
            Map<Node, Integer> depth = forward ? fromDepth : toDepth;
            Map<Node, Integer> otherDepth = forward ? toDepth : fromDepth;

            List<Node> next = new ArrayList<>();
            Node meeting = null;
            int fewest = Integer.MAX_VALUE;
            for (Node node : front) {
                for (Node link : node.links) {
                    if (parent.containsKey(link)) {
                        continue;
                    }
                    if (link.avoidUntil > nowTick && link != from && link != to) {
                        continue; // it failed recently: route around it if there's another way
                    }
                    parent.put(link, node);
                    depth.put(link, depth.get(node) + 1);
                    next.add(link);
                    Integer there = otherDepth.get(link);
                    if (there != null && depth.get(link) + there < fewest) {
                        fewest = depth.get(link) + there;
                        meeting = link;
                    }
                }
            }
            if (meeting != null) {
                LinkedList<BlockPos> path = new LinkedList<>();
                for (Node node = meeting; node != null; node = fromParent.get(node)) {
                    path.addFirst(node.pos);
                }
                for (Node node = toParent.get(meeting); node != null; node = toParent.get(node)) {
                    path.addLast(node.pos);
                }
                return path;
            }
            if (forward) {
                fromFront = next;
            } else {
                toFront = next;
            }
        }
        return null;
    }

    // The waypoint at this spot (within `radiusSqr`), or a new one, marked as an anchor: a hunting ground
    public Node ensureAnchor(BlockPos pos, long now, double radiusSqr) {
        Node node = nearest(pos, radiusSqr);
        if (node == null) {
            node = add(pos, now);
        }
        node.anchor = true;
        node.lastUsed = now;
        return node;
    }

    // Takes in another Yukkuri's map. Waypoints that land close to ones already here merge with them,
    // which joins the two maps up where they overlap. A link is only copied across if it is short enough and has a
    // clear line between its ends (`linkOk`): once two waypoints have merged with others, a link that was fine on
    // the other Yukkuri's map can end up running through a wall or out to a great length on this one.
    public void mergeFrom(WaypointMap other, long now, BiPredicate<BlockPos, BlockPos> sameSpot,
                          BiPredicate<BlockPos, BlockPos> linkOk, double maxLinkSqr, BlockPos... keep) {
        Map<Node, Node> mapped = new HashMap<>();
        for (Node theirs : other.nodes) {
            Node ours = addOrMerge(theirs.pos, now, sameSpot);
            ours.anchor |= theirs.anchor;
            mapped.put(theirs, ours);
        }
        for (Node theirs : other.nodes) {
            for (Node linked : theirs.links) {
                Node a = mapped.get(theirs);
                Node b = mapped.get(linked);
                boolean tunnel = theirs.tunnels.contains(linked);
                if (a != b && !a.links.contains(b) && a.pos.distSqr(b.pos) <= maxLinkSqr
                        && (tunnel || linkOk.test(a.pos, b.pos))) {
                    if (tunnel) {
                        linkTunnel(a, b); // dug through the ground: no clear line, and it is no less real for that
                    } else {
                        link(a, b);
                    }
                }
            }
        }
        prune(keep);
    }

    // ---- saving ----

    public long[] savePositions() {
        return nodes.stream().mapToLong(node -> node.pos.asLong()).toArray();
    }

    // Links as pairs of indexes into the position list
    public int[] saveLinks() {
        Map<Node, Integer> index = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            index.put(nodes.get(i), i);
        }
        List<Integer> pairs = new ArrayList<>();
        for (Node node : nodes) {
            for (Node linked : node.links) {
                int a = index.get(node);
                int b = index.get(linked);
                if (a < b) {
                    pairs.add(a);
                    pairs.add(b);
                }
            }
        }
        return pairs.stream().mapToInt(Integer::intValue).toArray();
    }

    // Which links are tunnels, as pairs of indexes (like saveLinks)
    public int[] saveTunnels() {
        Map<Node, Integer> index = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            index.put(nodes.get(i), i);
        }
        List<Integer> pairs = new ArrayList<>();
        for (Node node : nodes) {
            for (Node other : node.tunnels) {
                int a = index.get(node);
                int b = index.get(other);
                if (a < b) {
                    pairs.add(a);
                    pairs.add(b);
                }
            }
        }
        return pairs.stream().mapToInt(Integer::intValue).toArray();
    }

    // Call straight after load: marks those links as tunnels
    public void loadTunnels(int[] pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i] < nodes.size() && pairs[i + 1] < nodes.size()) {
                linkTunnel(nodes.get(pairs[i]), nodes.get(pairs[i + 1]));
            }
        }
    }

    // Dead-end labels as pairs: the waypoint's position, then the time it was labelled
    public long[] saveDeadEnds() {
        List<Long> pairs = new ArrayList<>();
        for (Node node : nodes) {
            if (node.deadEndSince >= 0) {
                pairs.add(node.pos.asLong());
                pairs.add(node.deadEndSince);
            }
        }
        return pairs.stream().mapToLong(Long::longValue).toArray();
    }

    // Call after load: puts the labels back on the waypoints at those positions
    public void loadDeadEnds(long[] pairs) {
        Map<Long, Node> byPos = new HashMap<>();
        for (Node node : nodes) {
            byPos.putIfAbsent(node.pos.asLong(), node);
        }
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Node node = byPos.get(pairs[i]);
            if (node != null) {
                node.deadEndSince = pairs[i + 1];
            }
        }
    }

    public void load(long[] positions, int[] links, long now) {
        nodes.clear();
        for (long position : positions) {
            nodes.add(new Node(BlockPos.of(position), now));
        }
        for (int i = 0; i + 1 < links.length; i += 2) {
            if (links[i] < nodes.size() && links[i + 1] < nodes.size()) {
                link(nodes.get(links[i]), nodes.get(links[i + 1]));
            }
        }
    }
}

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
import java.util.PriorityQueue;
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
        public long lastUsed;
        public int failures;   // times the Yukkuri couldn't get to it; too many and it's forgotten
        public int avoidUntil; // after a failure it's skipped until this tick (the owner's tick count)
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
    private static final double MERGE_RADIUS_SQR = 25.0; // a new waypoint within 5 blocks of an old one reuses it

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
    }

    public void remove(Node node) {
        nodes.remove(node);
        for (Node other : node.links) {
            other.links.remove(node);
        }
        node.links.clear();
    }

    // Forgets the least recently used waypoints once there are too many, never the ones near `keep`
    public void prune(BlockPos... keep) {
        while (nodes.size() > MAX_NODES) {
            Node oldest = null;
            for (Node node : nodes) {
                boolean protectedNode = false;
                for (BlockPos spot : keep) {
                    if (spot != null && node.pos.distSqr(spot) <= MERGE_RADIUS_SQR) {
                        protectedNode = true;
                    }
                }
                if (!protectedNode && (oldest == null || node.lastUsed < oldest.lastUsed)) {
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
                if (gone.contains(b) || a.pos.distSqr(b.pos) > MERGE_RADIUS_SQR) {
                    continue;
                }
                tests++;
                if (!sameSpot.test(a.pos, b.pos)) {
                    continue;
                }
                boolean keepA = isProtected(a, keep) == isProtected(b, keep)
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
                link(survivor, linked);
            }
        }
        survivor.lastUsed = Math.max(survivor.lastUsed, other.lastUsed);
        survivor.failures = Math.min(survivor.failures, other.failures);
        survivor.avoidUntil = Math.min(survivor.avoidUntil, other.avoidUntil);
        survivor.deadEndSince = (survivor.deadEndSince >= 0 && other.deadEndSince >= 0)
                ? Math.max(survivor.deadEndSince, other.deadEndSince) : -1; // only a dead end if both agree
    }

    // The shortest chain of waypoints from one to the other (by walking distance along the links),
    // or null if they aren't connected
    @Nullable
    public List<BlockPos> route(Node from, Node to, int nowTick) {
        record Entry(Node node, double distance) {
        }
        Map<Node, Double> best = new HashMap<>();
        Map<Node, Node> previous = new HashMap<>();
        PriorityQueue<Entry> queue = new PriorityQueue<>(Comparator.comparingDouble(Entry::distance));
        best.put(from, 0.0);
        queue.add(new Entry(from, 0.0));

        while (!queue.isEmpty()) {
            Entry entry = queue.poll();
            if (entry.distance() > best.getOrDefault(entry.node(), Double.MAX_VALUE)) {
                continue;
            }
            if (entry.node() == to) {
                break;
            }
            for (Node next : entry.node().links) {
                if (next.avoidUntil > nowTick && next != to) {
                    continue; // it failed recently: route around it if there's another way
                }
                double distance = entry.distance() + Math.sqrt(entry.node().pos.distSqr(next.pos));
                if (distance < best.getOrDefault(next, Double.MAX_VALUE)) {
                    best.put(next, distance);
                    previous.put(next, entry.node());
                    queue.add(new Entry(next, distance));
                }
            }
        }
        if (!best.containsKey(to)) {
            return null;
        }
        LinkedList<BlockPos> path = new LinkedList<>();
        for (Node node = to; node != null; node = previous.get(node)) {
            path.addFirst(node.pos);
        }
        return path;
    }

    // Takes in another Yukkuri's map. Waypoints that land close to ones already here merge with them,
    // which joins the two maps up where they overlap.
    public void mergeFrom(WaypointMap other, long now, BiPredicate<BlockPos, BlockPos> sameSpot, BlockPos... keep) {
        Map<Node, Node> mapped = new HashMap<>();
        for (Node theirs : other.nodes) {
            mapped.put(theirs, addOrMerge(theirs.pos, now, sameSpot));
        }
        for (Node theirs : other.nodes) {
            for (Node linked : theirs.links) {
                link(mapped.get(theirs), mapped.get(linked));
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
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            BlockPos pos = BlockPos.of(pairs[i]);
            for (Node node : nodes) {
                if (node.pos.equals(pos)) {
                    node.deadEndSince = pairs[i + 1];
                    break;
                }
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

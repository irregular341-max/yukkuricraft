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

        private Node(BlockPos pos, long lastUsed) {
            this.pos = pos;
            this.lastUsed = lastUsed;
        }
    }

    private static final int MAX_NODES = 200;
    private static final double MERGE_RADIUS_SQR = 25.0; // a new waypoint within 5 blocks of an old one reuses it

    private final List<Node> nodes = new ArrayList<>();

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

package yukkuricraft.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// An easy place is the physical home of a Yukkuri: the little room it lives in. The nest block (where the food is
// stockpiled and the family sleeps) is just one cell inside it.
//
// A room is made of connected floor cells at one height, each with a solid ceiling right above it. It can be any
// shape that fits in 3x3 blocks (2x1, 1x3, 2x2, 3x3...). Ideally it has exactly one entrance: a single open cell
// next to the room, or a single step up out of it (a room dug down into the ground is entered by a ramp). Rooms that don't fit, or that are open to the outside, are just rated poorly.
//
//   top view of a 2x2 room        score:
//   # # # #                       the average quality of its faces (walls, ceiling, floor), scaled so that a
//   # N . #                       perfect plank room scores 27, plus a bonus for size (slightly larger is
//   # . . #                       better) and one for having exactly one entrance.
//   # # E #  <- the one entrance
//
// Each face is worth 3 for planks, 2 for any other built block, 1 for a natural block (dirt, stone, logs...)
// and 0 for nothing solid (see NestQuality.faceScore).
public record EasyPlace(List<BlockPos> cells, List<BlockPos> exits, int score, boolean tooOpen) {
    public static final int MAX_CELLS = 9;
    public static final int MAX_SPAN = 3; // longest side, in blocks
    // Size bonus by number of cells (index = cells): slightly larger is better, with no gain past 6
    private static final int[] SIZE_BONUS = {0, 0, 0, 2, 4, 6, 8, 8, 8, 8};

    // The room that contains this cell (the nest block, usually) and how good it is
    public static EasyPlace find(Level level, BlockPos start) {
        if (!isRoomCell(level, start)) {
            return open(level, start);
        }
        List<BlockPos> cells = new ArrayList<>();
        List<BlockPos> exits = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos first = start.immutable();
        cells.add(first);
        seen.add(first);
        queue.add(first);
        int minX = first.getX(), maxX = minX, minZ = first.getZ(), maxZ = minZ;

        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(dir);
                if (!seen.add(next)) {
                    continue;
                }
                if (isRoomCell(level, next)) {
                    cells.add(next);
                    queue.add(next);
                    minX = Math.min(minX, next.getX());
                    maxX = Math.max(maxX, next.getX());
                    minZ = Math.min(minZ, next.getZ());
                    maxZ = Math.max(maxZ, next.getZ());
                    if (cells.size() > MAX_CELLS || maxX - minX + 1 > MAX_SPAN || maxZ - minZ + 1 > MAX_SPAN) {
                        return open(level, start); // a hall or a cave, not a snug little room
                    }
                } else if (NestQuality.isPassable(level, next)) {
                    exits.add(next); // open, but with no roof or floor of its own: a way in or out
                } else if (NestQuality.faceScore(level, next) > 0 && NestQuality.isPassable(level, next.above())) {
                    exits.add(next); // a step up: a way out over a low wall block, like the ramp of a room dug down
                }
            }
        }
        if (exits.isEmpty()) {
            return new EasyPlace(cells, exits, 0, false); // walled in: nobody can get to it
        }
        BlockPos entrance = exits.getFirst();
        int score = score(level, cells, entrance, true) + (exits.size() == 1 ? NestQuality.OPENING_BONUS : 0);
        return new EasyPlace(cells, exits, score, false);
    }

    // A cell with open space and a solid ceiling right above it
    private static boolean isRoomCell(Level level, BlockPos pos) {
        return NestQuality.isPassable(level, pos) && NestQuality.faceScore(level, pos.above()) > 0;
    }

    // Too big or too open to be a room: rated as the single cell it is, with every open side counting against it
    private static EasyPlace open(Level level, BlockPos start) {
        BlockPos cell = start.immutable();
        List<BlockPos> exits = new ArrayList<>();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (NestQuality.isPassable(level, cell.relative(dir))) {
                exits.add(cell.relative(dir));
            }
        }
        return new EasyPlace(List.of(cell), exits, score(level, List.of(cell), null, false), true);
    }

    // Quality of the walls, ceiling and floor around these cells, on the same scale whatever the size: a perfect
    // plank room is 27. The entrance (if any) isn't a wall, so it isn't counted. With sizeBonus, the room's size
    // adds to the score. Also used to rate a burrow before it's dug, when the cells are still solid.
    public static int score(Level level, Collection<BlockPos> cells, BlockPos entrance, boolean sizeBonus) {
        Set<BlockPos> inside = new HashSet<>(cells);
        int sum = 0;
        int faces = 0;
        for (BlockPos cell : inside) {
            sum += NestQuality.faceScore(level, cell.above()) + NestQuality.faceScore(level, cell.below());
            faces += 2;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = cell.relative(dir);
                if (inside.contains(next) || next.equals(entrance)) {
                    continue;
                }
                sum += NestQuality.faceScore(level, next);
                faces++;
            }
        }
        int score = Math.round(sum * 9.0f / faces);
        return sizeBonus ? score + SIZE_BONUS[Math.min(inside.size(), MAX_CELLS)] : score;
    }

    // The cell furthest from the entrance: the best place for a nest block
    public BlockPos deepestCell() {
        if (this.exits.isEmpty()) {
            return this.cells.getFirst();
        }
        BlockPos entrance = this.exits.getFirst();
        BlockPos deepest = this.cells.getFirst();
        for (BlockPos cell : this.cells) {
            if (cell.distSqr(entrance) > deepest.distSqr(entrance)) {
                deepest = cell;
            }
        }
        return deepest;
    }

    // "2x2 room, 4 cells, one entrance"
    public String describe() {
        if (this.tooOpen) {
            return "open space (not a snug room)";
        }
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos cell : this.cells) {
            minX = Math.min(minX, cell.getX());
            maxX = Math.max(maxX, cell.getX());
            minZ = Math.min(minZ, cell.getZ());
            maxZ = Math.max(maxZ, cell.getZ());
        }
        String entrances = this.exits.isEmpty() ? "no way in"
                : this.exits.size() == 1 ? "one entrance" : this.exits.size() + " openings";
        return Math.min(maxX - minX + 1, maxZ - minZ + 1) + "x" + Math.max(maxX - minX + 1, maxZ - minZ + 1)
                + " room, " + this.cells.size() + (this.cells.size() == 1 ? " cell, " : " cells, ") + entrances;
    }
}

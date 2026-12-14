package com.whitecloud233.modid.omniparticles.forms;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** Read-only seven-depth footprint. Exact breadth, drop and step limits come from the Bedrock predictor. */
public final class PuddleFlow {
    private static final int MAX_STEP = 40, MAX_DROP = 32, MAX_CELLS = 1500, SLOPE = 4;
    public enum Terrain { BLOCKED, OPEN, WATER }
    public record Cell(BlockPos pos, int depth, int arrival) {}
    private record Node(BlockPos pos, int depth, int step) {}

    private final BlockPos origin;
    private final int depth, falling;
    private final Function<BlockPos, Terrain> reader;
    private final Map<BlockPos, Terrain> cache = new HashMap<>();
    private final Map<BlockPos, Node> seen = new LinkedHashMap<>();
    private final ArrayDeque<Node> pending = new ArrayDeque<>();
    private final Map<BlockPos, Integer> scores = new HashMap<>();

    PuddleFlow(BlockPos origin, float scale, int extra, Function<BlockPos, Terrain> reader) {
        this.origin = origin.immutable();
        this.depth = Math.max(1, Math.round(7 * scale) + extra);
        falling = depth + 1;
        this.reader = reader;
        Node root = new Node(this.origin, 0, 0);
        seen.put(this.origin, root);
        pending.add(root);
    }

    /** Process a bounded number of queued cells on the owning level thread. */
    boolean step(int limit) {
        while (limit-- > 0 && !pending.isEmpty()) {
            Node node = pending.removeFirst();
            Node newest = seen.get(node.pos);
            if (node.step >= MAX_STEP || newest.depth != node.depth || terrain(node.pos) == Terrain.WATER) continue;
            BlockPos down = node.pos.below();
            Terrain below = terrain(down);
            if (below != Terrain.BLOCKED) {
                if (below == Terrain.OPEN && origin.getY() - down.getY() <= MAX_DROP) put(down, falling, node.step + 1);
                continue;
            }
            int level = node.depth == falling ? 1 : node.depth + 1;
            if (level > depth) continue;
            scores.clear();
            int best = SLOPE + 1;
            for (Direction face : Direction.Plane.HORIZONTAL) {
                BlockPos next = node.pos.relative(face);
                Terrain kind = terrain(next);
                if (next.equals(origin) || kind == Terrain.BLOCKED) continue;
                int cost = kind == Terrain.WATER ? 0 : slope(next, node.pos);
                scores.put(next, cost);
                best = Math.min(best, cost);
            }
            for (Direction face : Direction.Plane.HORIZONTAL) {
                BlockPos next = node.pos.relative(face);
                if (scores.getOrDefault(next, Integer.MAX_VALUE) == best) put(next, level, node.step + 1);
            }
        }
        return pending.isEmpty();
    }

    private void put(BlockPos position, int level, int step) {
        Node old = seen.get(position);
        if (old != null && old.depth <= level || old == null && seen.size() >= MAX_CELLS) return;
        Node next = new Node(position, level, old == null ? step : old.step);
        seen.put(position, next);
        pending.add(new Node(position, level, step));
    }

    private Terrain terrain(BlockPos at) { return cache.computeIfAbsent(at, reader); }

    private int slope(BlockPos from, BlockPos parent) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        ArrayDeque<Integer> distances = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(from);
        distances.add(0);
        visited.add(from);
        visited.add(parent);
        while (!queue.isEmpty()) {
            int count = distances.removeFirst();
            BlockPos now = queue.removeFirst();
            if (terrain(now.below()) != Terrain.BLOCKED) return count;
            if (count == SLOPE) continue;
            for (Direction face : Direction.Plane.HORIZONTAL) {
                BlockPos other = now.relative(face);
                if (visited.add(other) && terrain(other) == Terrain.OPEN) {
                    queue.add(other);
                    distances.add(count + 1);
                }
            }
        }
        return SLOPE + 1;
    }

    public BlockPos origin() { return origin; }

    List<Cell> footprint() {
        List<Cell> cells = new ArrayList<>(seen.size());
        for (Node node : seen.values()) {
            int encoded = node.depth == falling ? 8 : (node.depth * 7 + depth - 1) / depth;
            cells.add(new Cell(node.pos, Mth.clamp(encoded,0,8), node.step));
        }
        return List.copyOf(cells);
    }
}

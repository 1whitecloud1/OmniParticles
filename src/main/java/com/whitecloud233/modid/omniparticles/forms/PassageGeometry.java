package com.whitecloud233.modid.omniparticles.forms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Resolves one thin lattice/door lane, then checks the grain-sized route and the normal exit body. */
final class PassageGeometry {
    private static final double PIXEL = 1.0 / 16.0;
    private static final double GRAIN = PIXEL * .5;

    record Lane(BlockPos gate, Direction direction, Vec3 aperture, Vec3 beyond, BlockState state, int rank, float thickness) {}

    private PassageGeometry() {}

    static Lane contact(ServerPlayer p, Vec3 feet, Vec3 heading) {
        double strongest = Math.max(Math.abs(heading.x), Math.abs(heading.z));
        if (strongest < .10) return null;
        Direction eastWest = heading.x > 0 ? Direction.EAST : Direction.WEST;
        Direction northSouth = heading.z > 0 ? Direction.SOUTH : Direction.NORTH;
        Direction first = Math.abs(heading.x) >= Math.abs(heading.z) ? eastWest : northSouth;
        Direction second = first == eastWest ? northSouth : eastWest;
        Lane lane = contact(p, feet, first);
        double component = second.getAxis() == Direction.Axis.X ? Math.abs(heading.x) : Math.abs(heading.z);
        return lane != null || component < Math.max(.10, strongest * .3) ? lane : contact(p, feet, second);
    }

    static Lane contact(ServerPlayer p, Vec3 feet, Direction direction) {
        Vec3 normal = Vec3.atLowerCornerOf(direction.getNormal());
        boolean xAxis = direction.getAxis() == Direction.Axis.X;
        Vec3 tangent = xAxis ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        double w = p.getBbWidth(), h = p.getBbHeight();
        double reach = w * .5 + .17;
        Vec3 center = feet.add(0, h * .5, 0);
        // Authoritative sweeps cover a normal contact as well as a head touching a lintel.
        // We still only accept an actual thin block near the leading face.
        Lane best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (double y : new double[] {.25, .56, .87}) {
            for (double side : new double[] {0, -.38, .38}) {
                Vec3 start = feet.add(0, h * y, 0).add(tangent.scale(w * side));
                Vec3 end = start.add(normal.scale(reach));
                if (!FormDimensions.loaded(p.level(), new AABB(start, end).inflate(.005))) continue;
                BlockHitResult hit = FormPhysics.clip(p, start, end);
                if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != direction.getOpposite()
                        || hit.getLocation().distanceToSqr(start) < Math.pow(Math.max(0, w * .5 - .065), 2)) continue;
                var at = hit.getBlockPos().immutable();
                BlockState state = p.level().getBlockState(at);
                if (!lattice(state)) continue;
                Lane lane = lane(p, feet, direction, center, at, state, hit.getLocation());
                if (lane == null) continue;
                double score = lane.rank * 99 + lane.aperture.distanceToSqr(center);
                if (score < bestScore) {
                    best = lane;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private static boolean lattice(BlockState block) {
        if (block.getBlock() instanceof DoorBlock) return !block.getValue(DoorBlock.OPEN);
        if (block.getBlock() instanceof FenceGateBlock) return !block.getValue(FenceGateBlock.OPEN);
        return block.getBlock() instanceof IronBarsBlock || block.is(BlockTags.FENCES);
    }

    private static Lane lane(ServerPlayer p, Vec3 feet, Direction dir, Vec3 body, BlockPos pos, BlockState state, Vec3 contact) {
        var boxes = state.getCollisionShape(p.level(), pos).toAabbs();
        if (boxes.isEmpty()) return null;
        boolean xAxis = dir.getAxis() == Direction.Axis.X;
        int sign = dir.getAxisDirection().getStep();
        AABB shape = boxes.stream().map(box -> box.move(pos))
                .min(Comparator.comparingDouble(box -> box.distanceToSqr(contact))).orElse(null);
        if (shape == null) return null;
        double low = xAxis ? shape.minX : shape.minZ, high = xAxis ? shape.maxX : shape.maxZ;
        if (state.getBlock() instanceof DoorBlock && high - low > .50) return null;
        double sideCell = xAxis ? pos.getZ() : pos.getX();
        double side = xAxis ? feet.z : feet.x;
        double y = Mth.clamp(body.y, pos.getY() + PIXEL / 2, pos.getY() + 1 - PIXEL / 2);
        double tangent = sideCell + (side < sideCell + .5 ? .25 : .75);
        int rank = 0;
        if (state.getBlock() instanceof DoorBlock) {
            double[] window = window(state);
            rank = 1;
            if (window != null) {
                double visibleY = pos.getY() + (window[1] + .5) * PIXEL;
                if (visibleY >= feet.y && visibleY <= feet.y + p.getBbHeight()) {
                    y = visibleY;
                    tangent = sideCell + (side < sideCell + .5 ? window[0] + .5 : 15.5 - window[0]) * PIXEL;
                    rank = 0;
                }
            }
            if (rank != 0) tangent = sideCell + (side < sideCell + .5 ? PIXEL * .5 : 1 - PIXEL * .5);
        }
        double middle = (low + high) * .5;
        double past = (sign > 0 ? high : low) + sign * GRAIN;
        Vec3 hole = xAxis ? new Vec3(middle, y, tangent) : new Vec3(tangent, y, middle);
        Vec3 outside = xAxis ? new Vec3(past, y, tangent) : new Vec3(tangent, y, past);
        return new Lane(pos, dir, hole, outside, state, rank, (float)(high-low));
    }

    private static double[] window(BlockState state) {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (state.getValue(DoorBlock.HALF) != DoubleBlockHalf.UPPER) {
            return path.equals("acacia_door") ? new double[] {7, 7} : null;
        }
        if (path.endsWith("copper_door")) return new double[] {7, 3};
        return switch (path) {
            case "oak_door", "iron_door" -> new double[] {5, 6};
            case "jungle_door", "bamboo_door" -> new double[] {7, 4};
            case "cherry_door", "acacia_door" -> new double[] {7, 2};
            default -> null; // Real thin panel; use the jamb, not a fabricated window.
        };
    }

    static Vec3 resolveExit(ServerPlayer p, Vec3 start, Lane lane) {
        boolean xAxis = lane.direction.getAxis() == Direction.Axis.X;
        int sign = lane.direction.getAxisDirection().getStep();
        double half = p.getBbWidth() * .5 + .03;
        double far = (xAxis ? lane.gate.getX() : lane.gate.getZ()) + (sign > 0 ? 1 : 0);
        double plane = (xAxis ? lane.beyond.x : lane.beyond.z) - sign * GRAIN;
        for (double along : new double[] {plane + sign * half, far + sign * half}) {
            Vec3 probe = xAxis ? new Vec3(along, start.y, start.z) : new Vec3(start.x, start.y, along);
            Vec3 landing = dryFloor(p, probe, 1.0, 3.0);
            if (landing != null && grainRoute(p, lane.beyond, landing.add(0, p.getBbHeight() * .5, 0))) {
                return landing;
            }
        }
        return null;
    }

    /** Check loaded feet, dry collision space, and an actual supporting surface. */
    static Vec3 dryFloor(ServerPlayer p, Vec3 estimate, double rise, double drop) {
        AABB template = p.getBoundingBox().move(estimate.subtract(p.position()));
        AABB scan = new AABB(template.minX, estimate.y - drop - .075, template.minZ,
                template.maxX, estimate.y + rise + .01, template.maxZ);
        if (!FormDimensions.loaded(p.level(), scan)) return null;
        List<Double> floors = new ArrayList<>();
        floors.add(estimate.y);
        for (var shape : p.level().getBlockCollisions(p, scan)) {
            for (AABB support : shape.toAabbs()) {
                if (support.maxY <= estimate.y + rise + .001 && support.maxY >= estimate.y - drop - .001) {
                    floors.add(support.maxY);
                }
            }
        }
        floors.sort(Comparator.comparingDouble(y -> Math.abs(y - estimate.y)));
        for (double y : floors) {
            Vec3 feet = new Vec3(estimate.x, y, estimate.z);
            AABB body = template.move(0, y - estimate.y, 0);
            if (!p.level().getFluidState(BlockPos.containing(feet)).isEmpty()
                    || !FormDimensions.clear(p, body) || !FormPhysics.support(p, body)) continue;
            return feet;
        }
        return null;
    }

    private static boolean grainRoute(ServerPlayer p, Vec3 start, Vec3 end) {
        int count = Math.max(1, (int)Math.ceil(start.distanceTo(end) / GRAIN));
        if (count > 160) return false;
        for (int i = 0; i <= count; i++) {
            Vec3 point = start.lerp(end, i / (double)count);
            if (!FormPhysics.blocksClear(p, new AABB(point, point).inflate(GRAIN * .5))) return false;
        }
        return true;
    }
}
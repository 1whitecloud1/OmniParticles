package com.whitecloud233.modid.omniparticles.combat;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import net.minecraft.world.phys.Vec3;

/** Stable Bedrock lattice addresses (particle_layout.py, VERSION=1). */
final class GrainRegions {
    private static final Vec3[] CELLS = new Vec3[GrainPool.CAPACITY];
    private static final BitSet SKELETON = new BitSet();
    private static final BitSet WINGS = new BitSet(), HALO = new BitSet(), CLAW = new BitSet();
    static final int[] FOREARM, SCOUT, DECOY, BACKFILL, CRITICAL_FILL;
    static {
        int[] start = {0, 192, 384, 832, 1024, 1216};
        double[] x = {2, -2, 0, 6, -6, 0}, y = {6, 6, 18, 18, 18, 28};
        int[] width = {4, 4, 8, 4, 4, 8}, height = {12, 12, 12, 12, 12, 8},
                depth = {4, 4, 4, 4, 4, 8}, rows = {12, 12, 14, 12, 12, 8};
        for (int p = 0; p < start.length; p++) {
            for (int i = 0; i < width[p] * rows[p] * depth[p]; i++) {
                CELLS[start[p] + i] = new Vec3(x[p] - width[p] * .5 + i % width[p] + .5,
                        y[p] - height[p] * .5 + (i / (width[p] * depth[p]) + .5) * height[p] / rows[p],
                        -depth[p] * .5 + (i / width[p]) % depth[p] + .5);
            }
        }
        for (int id : Arrays.copyOf(nearest(new Vec3(0, 19, 0), false), 24)) SKELETON.set(id);
        for (int i = 0; i < CELLS.length; i++) {
            Vec3 c = CELLS[i];
            if (Math.abs(c.x) < 1 || 14 < c.y && c.y < 23 && (int)c.y % 3 == 0
                    || 27 < c.y && c.y < 29 && c.z < -2) SKELETON.set(i);
            if (SKELETON.get(i)) continue;
            if (384 <= i && i < 832 && Math.abs(c.x) > (c.z > 1 ? 1 : c.z < -1 ? 3 : 2)) WINGS.set(i);
            if (1216 <= i && c.z > 0 && Math.abs(c.y - 28) < 3
                    && (i + (i - 1216) / 8 + (i - 1216) / 64) % 2 == 0) HALO.set(i);
            if (1024 <= i && i < 1216) CLAW.set(i);
        }
        int[] nearArm = nearest(new Vec3(-6,15,0),false);
        FOREARM = java.util.stream.IntStream.concat(Arrays.stream(nearArm).filter(i -> i>=1024 && i<1216),
                Arrays.stream(nearArm).filter(i -> i<1024 || i>=1216)).toArray();
        SCOUT = new int[200];
        System.arraycopy(nearest(new Vec3(0, 29, -3), false), 0, SCOUT, 0, 112);
        System.arraycopy(nearest(new Vec3(6, 23, 0), false), 0, SCOUT, 112, 44);
        System.arraycopy(nearest(new Vec3(-6, 23, 0), false), 0, SCOUT, 156, 44);
        DECOY = java.util.stream.IntStream.range(0, 864).map(i -> 2 * i + 1).toArray();
        BACKFILL = nearest(new Vec3(0,17,-2),false);
        CRITICAL_FILL = nearest(new Vec3(0,17,-2),true);
    }

    private GrainRegions() {}

    static int[] nearest(Vec3 where, boolean protectSkeleton) {
        Integer[] order = new Integer[CELLS.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Comparator<Integer> byDistance = Comparator.comparingDouble(i -> CELLS[i].distanceToSqr(where));
        if (protectSkeleton) byDistance = Comparator.<Integer, Boolean>comparing(SKELETON::get).thenComparing(byDistance);
        Arrays.sort(order, byDistance);
        return Arrays.stream(order).mapToInt(Integer::intValue).toArray();
    }

    static BitSet socket(String name) {
        return switch (name) {
            case "wings" -> WINGS;
            case "halo" -> HALO;
            case "claw" -> CLAW;
            default -> throw new IllegalArgumentException("Invalid organ " + name);
        };
    }
}

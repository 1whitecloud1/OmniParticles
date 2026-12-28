package com.whitecloud233.modid.omniparticles.study;

import net.minecraft.world.phys.Vec3;

/** One 60-second relay. Only a manually requested run suspends automatic boat assembly. */
final class BioCourse {
    private final boolean manual;
    private final long until;
    private Vec3 start;
    private int stage;

    BioCourse(Vec3 start, long now, boolean manual) {
        this.start = start;
        this.manual = manual;
        until = now + 1200;
    }

    boolean expired(long now) { return now >= until; }
    boolean practicing(long now) { return manual && !expired(now); }

    String advance(Vec3 at, boolean wet, boolean land) {
        String goal;
        if (stage == 0) {
            if (!land || wet || start.subtract(at).horizontalDistanceSqr() < 9) return null;
            goal = "dry_goal";
        } else if (stage == 1) {
            if (!wet) { start = at; return null; }
            if (start.subtract(at).horizontalDistanceSqr() < 4) return null;
            goal = "wet_goal";
        } else {
            if (stage != 2 || !land || wet || Math.abs(at.y - start.y) < 1) return null;
            goal = "high_goal";
        }
        stage++;
        start = at;
        return goal;
    }
}

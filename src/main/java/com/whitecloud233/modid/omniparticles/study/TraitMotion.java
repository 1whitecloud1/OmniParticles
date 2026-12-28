package com.whitecloud233.modid.omniparticles.study;

import net.minecraft.world.phys.Vec3;

/** Terrain and distance evidence for a single mimic or a single use of a grafted trait. */
final class TraitMotion {
    final Trait trait;
    private Vec3 start;
    private double apex;

    TraitMotion(Trait trait, Vec3 start) {
        this.trait = trait;
        this.start = start;
        apex = start.y;
    }

    boolean reproduced(Vec3 at, boolean wet, boolean ground, double dy) {
        if (trait == Trait.SWIM ? !wet : ground) { start = at; return false; }
        if (trait == Trait.GLIDE && at.y > start.y) start = at;
        return switch (trait) {
            case GLIDE -> start.y - at.y >= .55 && dy <= 0;
            case LEAP -> at.y - start.y >= .55;
            case SWIM -> at.subtract(start).horizontalDistanceSqr() >= 1.75 * 1.75;
        };
    }

    boolean adapted(Vec3 at, boolean wet, boolean ground) {
        apex = Math.max(apex, at.y);
        return switch (trait) {
            case GLIDE -> ground && start.y - at.y >= .55;
            case SWIM -> wet && at.subtract(start).horizontalDistanceSqr() >= 2.25;
            case LEAP -> ground && apex - start.y >= .7 && (at.y - start.y >= .5
                    || at.subtract(start).horizontalDistanceSqr() >= 2.25);
        };
    }

    static Vec3 velocity(Trait trait, Vec3 heading, Vec3 v, boolean boosted) {
        return switch (trait) {
            case LEAP -> heading.scale(.32).add(0, boosted ? .66 : .55, 0);
            case SWIM -> heading.scale(boosted ? .55 : .42);
            case GLIDE -> new Vec3(v.x, Math.max(v.y, boosted ? -.07 : -.11), v.z);
        };
    }
}

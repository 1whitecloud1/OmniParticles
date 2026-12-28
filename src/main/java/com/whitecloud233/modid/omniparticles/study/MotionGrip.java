package com.whitecloud233.modid.omniparticles.study;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** A five-second wall relay. A second contact counts only once it settles. */
final class MotionGrip {
    private Direction face;
    private Vec3 start;
    private long last, until;
    private boolean changed;

    void offer(long now) { until = now + 100; }
    boolean available(long now) { return now < until; }
    void consume() { until = 0; }

    boolean contact(Direction current, Vec3 at, boolean stable, long now) {
        if (current != face || now - last > 10) {
            changed = face != null && current != face && now - last <= 100
                    && start.distanceToSqr(at) > .36 && available(now);
            face = current;
            start = at;
            offer(now);
        }
        last = now;
        if (!stable || !changed) return false;
        changed = false;
        consume();
        return true;
    }
}

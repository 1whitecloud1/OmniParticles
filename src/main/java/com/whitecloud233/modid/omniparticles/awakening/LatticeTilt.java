package com.whitecloud233.modid.omniparticles.awakening;

import net.minecraft.world.phys.Vec3;

/** One launch and its five-step return. Reversing the tilt keeps the first home lane. */
final class LatticeTilt {
    static final double FACE = 5.55;
    static final int CONTACT = CastClock.ticks(13), RETURN = 30, END = 48;
    final Vec3 home, launch;
    final long start;
    final ElementBeat beat;
    Vec3 last;
    private Vec3 face;
    private boolean contacted;

    LatticeTilt(long start, Vec3 center, Vec3 axis, Vec3 pos, LatticeTilt previous, ElementBeat beat) {
        this.start = start;
        this.beat = beat;
        launch = last = pos;
        home = previous == null ? pos : previous.home;
        Vec3 plane = pos.add(axis.scale(FACE - pos.subtract(center).dot(axis)));
        face = new Vec3(plane.x, home.y, plane.z);
    }

    Vec3 point(int age) {
        if (age < CONTACT && !contacted) {
            double t = Math.max(0, (age / 20. - .12) / .30);
            double u = t * t;
            return launch.lerp(face, u).add(0, .7 * Math.sin(Math.PI * u), 0);
        }
        if (age <= RETURN) return face;
        if (age >= END) return home;
        int step = (int)(2.5 * (1 - Math.cos(Math.PI * (age - RETURN) / (END - RETURN))));
        return face.lerp(home, step / 5.);
    }

    boolean advance(int age, Vec3 end, boolean blocked) {
        last = end;
        if (blocked) face = end;
        if (contacted || !blocked && age < CONTACT) return false;
        contacted = true;
        return true;
    }
}

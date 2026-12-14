package com.whitecloud233.modid.omniparticles.forms;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Temporary controller input. Server positions and collision never come from this packet. */
public final class MovementIntent {
    public static final int FORWARD = 1, BACK = 2, LEFT = 4, RIGHT = 8, JUMP = 16, SNEAK = 32;
    public static final int VALID_BITS = FORWARD | BACK | LEFT | RIGHT | JUMP | SNEAK;
    private int bits;
    private long until;

    public boolean accept(String input, long now) {
        final int next;
        try {
            next = Integer.parseInt(input);
        } catch (NumberFormatException invalid) {
            return false;
        }
        if ((next & ~VALID_BITS) != 0) return false;
        bits = next;
        until = now + 12;
        return true;
    }

    public void clear() { bits = 0; until = 0; }

    public int bits(long now) { return now < until ? bits : 0; }

    public static boolean set(int bits, int flag) { return (bits & flag) != 0; }

    static Vec3 horizontal(int bits, float yaw) {
        double ahead = (set(bits, FORWARD) ? 1 : 0) - (set(bits, BACK) ? 1 : 0);
        double side = (set(bits, LEFT) ? 1 : 0) - (set(bits, RIGHT) ? 1 : 0);
        float rad = yaw * Mth.DEG_TO_RAD;
        double sin = Mth.sin(rad), cos = Mth.cos(rad);
        return new Vec3(-sin * ahead + cos * side, 0, cos * ahead + sin * side).normalize();
    }
}

package com.whitecloud233.modid.omniparticles.awakening;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Geometry is bounded independently of how many hits the server pays. */
final class StrikeFeedback {
    static final int LIMIT = 4;
    private final List<Vec3> contacts = new ArrayList<>(LIMIT);
    private final List<Vec3> lines = new ArrayList<>(LIMIT * 2);
    private int count;
    boolean heavy, burst;
    int hand;

    void hit(Vec3 at) {
        count++;
        if (contacts.size() < LIMIT && !contacts.contains(at)) contacts.add(at);
    }

    void line(Vec3 from, Vec3 to) {
        if (lines.size() >= LIMIT * 2) return;
        lines.add(from);
        lines.add(to);
    }

    int count() { return count; }
    Vec3 first() { return contacts.isEmpty() ? null : contacts.get(0); }
    boolean hasLines() { return !lines.isEmpty(); }
    List<Vec3> contacts() { return List.copyOf(contacts); }
    List<Vec3> lines() { return List.copyOf(lines); }

    void clear() {
        contacts.clear();
        lines.clear();
        count = hand = 0;
        heavy = burst = false;
    }
}

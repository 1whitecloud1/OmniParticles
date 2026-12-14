package com.whitecloud233.modid.omniparticles.combat;

/** Stable reserved slot masks. One bit is one feather/prism, not a body-grain count. */
final class OrganSlots {
    private int maximum, free;
    private long regen;
    OrganSlots(int count, long tick) {
        maximum = count; free = mask(count); regen = tick;
    }
    static int mask(int count) { return (1 << count) - 1; }
    int free() { return free; }
    int maximum() { return maximum; }
    int count() { return Integer.bitCount(free); }
    int take(int amount, long now) {
        if (free == mask(maximum)) regen = now;
        int taken = 0;
        for (int i = 0; i < amount && free != 0; i++) {
            int bit = Integer.lowestOneBit(free);
            free ^= bit;
            taken |= bit;
        }
        return taken;
    }
    void give(int slots) { free |= slots & mask(maximum); }
    void refill(long now) { free = mask(maximum); regen = now; }
    void advance(int desired, int leased, boolean suspended, long now, int interval) {
        maximum = desired; free &= mask(maximum);
        int missing = mask(maximum) & ~(free | leased);
        if (missing == 0 || suspended) regen = now;
        else if (now - regen >= interval) {
            free |= Integer.lowestOneBit(missing);
            regen = now;
        }
    }
}

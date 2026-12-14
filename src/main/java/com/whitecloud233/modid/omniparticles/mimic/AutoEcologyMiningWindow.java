package com.whitecloud233.modid.omniparticles.mimic;

/** Time bounds shared by the loaded-world adapter and its plain-Java checks. */
final class AutoEcologyMiningWindow {
    private static final int BREAK_CHAIN_GRACE_TICKS = 22;
    private static final int STOP_PACKET_GRACE_TICKS = 10;
    // Never treat a stalled vanilla dig as an unbounded source of ecology facts.
    private static final int MAX_CONTINUOUS_SAMPLE_TICKS = 1200;
    private AutoEcologyMiningWindow() {}

    static boolean active(int elapsed, float progressPerTick) {
        return elapsed >= 0 && elapsed <= MAX_CONTINUOUS_SAMPLE_TICKS
                && Float.isFinite(progressPerTick) && progressPerTick > 0
                && elapsed <= Math.ceil(1.0 / progressPerTick) + STOP_PACKET_GRACE_TICKS;
    }

    static boolean recentBreak(long now, long brokenAt) {
        return now >= brokenAt && now - brokenAt < BREAK_CHAIN_GRACE_TICKS;
    }
}

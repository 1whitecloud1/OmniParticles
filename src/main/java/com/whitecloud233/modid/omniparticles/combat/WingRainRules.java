package com.whitecloud233.modid.omniparticles.combat;

/** Shared clock and geometry. All durations here are Forge ticks (20 Hz), not AddOn steps (30 Hz). */
public final class WingRainRules {
    public static final int SLOT = 3216, PARAMETER = 8;
    // The shared hold dispatcher is the one caller that converts source steps itself.
    static final int HOLD_SOURCE = 18;
    static final int GATHER = 18, TURN = 6, SWEEP = 10, BLOOM = 16;
    static final int LAUNCH = GATHER + TURN, IMPACT = LAUNCH + SWEEP, LIFETIME = IMPACT + BLOOM;
    static final int COOLDOWN = 18 * 20, STEP = 2, MAX_HITS = 24;
    static final double HALF_WIDTH = 5.25, HALF_HEIGHT = 3, REACH = 24;
    static final int LANES = 7;
    private static final double LANE_WIDTH = 2 * HALF_WIDTH / LANES;

    private WingRainRules() {}

    static String secondary(boolean gust, boolean stuck, boolean rain) {
        if (gust) return stuck ? "coast_recall" : "coast";
        if (stuck) return "recall";
        return rain ? "rain" : "launch";
    }

    static String tap(String binding) {
        return switch (binding) {
            case "coast_recall" -> "coast";
            case "rain" -> "launch";
            default -> binding;
        };
    }

    static double laneCenter(int lane) {
        return (lane + .5) * LANE_WIDTH - HALF_WIDTH;
    }

    static int lane(double across, double height) {
        if (!(Math.abs(across) <= HALF_WIDTH && Math.abs(height) <= HALF_HEIGHT)) return -1;
        return Math.min(LANES - 1, (int) ((across + HALF_WIDTH) / LANE_WIDTH));
    }

    /** Resolve complete strips from the launch clock; a delayed update cannot skip a strip. */
    static double front(long age, double reach) {
        long elapsed = Math.min(SWEEP, Math.max(0, age - LAUNCH));
        return reach * (elapsed / STEP * STEP) / SWEEP;
    }

    /** A gather update must never predict a lock, even if the next packet is delayed. */
    public static double displayAge(float remainingSeconds, double elapsedSeconds) {
        int sample = Math.max(0, LIFETIME - Math.round(20 * remainingSeconds));
        double limit = sample < GATHER ? GATHER - .01 : LIFETIME;
        return Math.min(limit, sample + 20 * Math.max(0, elapsedSeconds));
    }

    public static float timeline(double age) {
        if (age < GATHER) return (float) (age / GATHER);
        if (age < LAUNCH) return (float) (1 + (age - GATHER) / TURN);
        if (age < IMPACT) return (float) (2 + (age - LAUNCH) / SWEEP);
        return (float) (3 + (age - IMPACT) / BLOOM);
    }

    /** Four visual bits sit above (never in place of) the twenty feather slots. */
    public static int opening(double age) {
        double source = age * 1.5;
        double amount = Math.min((source + 1) / 16, (LAUNCH * 1.5 + 10 - source) / 10);
        return (int) Math.round(15 * Math.max(0, Math.min(1, amount)));
    }
}

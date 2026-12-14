package com.whitecloud233.modid.omniparticles.body;

/** Exact source observer tick response: shown += (goal-shown)*0.6 at 30 Hz,
 * linear interpolation of before/shown inside that source tick. */
public final class ShardGlide {
    private ShardGlide() {}
    public static double weight(double seconds) {
        double ticks=Math.max(0,seconds*30),whole=Math.floor(ticks);
        return Math.pow(.4,whole)*(1-.6*(ticks-whole));
    }
    public static double speed(double seconds) {return -.6*30*Math.pow(.4,Math.floor(Math.max(0,seconds*30)));}
}

package com.whitecloud233.modid.omniparticles.combat;

/** Plain Java 17; no Forge bootstrap or game classes required. */
public final class WingRainRulesCheck {
    public static void main(String[] args) {
        check(WingRainRules.HOLD_SOURCE == 18 && WingRainRules.COOLDOWN == 360, "0.6 s hold / 18 s cooldown");
        check(WingRainRules.secondary(false, false, false).equals("launch"), "dry gust");
        check(WingRainRules.secondary(false, false, true).equals("rain"), "rain hold");
        check(WingRainRules.tap("rain").equals("launch"), "short press still launches");
        for (boolean rain : new boolean[]{false, true}) {
            check(WingRainRules.secondary(false, true, rain).equals("recall"), "stuck feathers override rain");
            check(WingRainRules.secondary(true, false, rain).equals("coast"), "gust always cuts thrust");
            check(WingRainRules.secondary(true, true, rain).equals("coast_recall"), "hold to recall in flight");
            check(WingRainRules.tap("coast_recall").equals("coast"), "tap while recalling cuts thrust");
        }
        int[] beats = {0, 18, 24, 34, 50};
        for (int i = 0; i < beats.length; i++) {
            int age = beats[i];
            check(WingRainRules.timeline(age) == i, "beat " + i);
            close(WingRainRules.displayAge((50 - age) / 20f, 0), age, "late snapshot " + i);
        }
        check(WingRainRules.timeline(WingRainRules.displayAge(1.65f, 2)) < 1, "no launch on a delayed lock");
        close(WingRainRules.displayAge(1.6f, .3), 24, "locked chime to launch");
        check(WingRainRules.opening(0) > 0 && WingRainRules.opening(15) == 15
                && WingRainRules.opening(34) == 0, "fan opens and folds");
        for (int i = 0; i < 7; i++) {
            double offset = WingRainRules.laneCenter(i);
            close(offset, (i - 3) * 1.5, "lane center");
            check(WingRainRules.lane(offset, 0) == i, "lane round trip");
        }
        check(WingRainRules.lane(-5.25, -3) == 0 && WingRainRules.lane(5.25, 3) == 6, "included boundaries");
        check(WingRainRules.lane(5.251, 0) == -1 && WingRainRules.lane(0, -3.01) == -1, "outside curtain");
        for (double reach : new double[]{6, 17, 24}) {
            for (int age = 0; age <= 50; age++) {
                int slices = Math.max(0, Math.min(5, (age - 24) / 2));
                close(WingRainRules.front(age, reach), reach * slices / 5, "sweep at " + age);
            }
            close(WingRainRules.front(30, reach), reach * .6, "missed tick catches up");
        }
        System.out.println("WingRainRulesCheck passed");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void close(double actual, double expected, String label) {
        check(Math.abs(actual - expected) < 1e-6, label + ": " + actual);
    }
}

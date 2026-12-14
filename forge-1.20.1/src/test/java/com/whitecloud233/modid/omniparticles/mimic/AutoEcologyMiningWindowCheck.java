package com.whitecloud233.modid.omniparticles.mimic;

import java.util.EnumSet;

public final class AutoEcologyMiningWindowCheck {
    public static void main(String[] args) {
        checkRule(AutoEcologyRules.Rule.TUNNEL, 40);
        checkRule(AutoEcologyRules.Rule.DEMOLISH, 80);
        check(!AutoEcologyMiningWindow.active(220, .01f));
        check(!AutoEcologyMiningWindow.active(1201, Float.MIN_VALUE));
        check(!AutoEcologyMiningWindow.active(-1, .01f));
        check(!AutoEcologyMiningWindow.active(0, 0));
        check(!AutoEcologyMiningWindow.active(0, Float.NaN));
        check(AutoEcologyMiningWindow.recentBreak(121,100));
        check(!AutoEcologyMiningWindow.recentBreak(122,100));
        var rules = new AutoEcologyRules();
        var tunnel = new AutoEcologyRules.Facts(EnumSet.of(AutoEcologyRules.Rule.TUNNEL), true, false);
        check(rules.choose(tunnel, 0, (id, snow) -> id, false) != null);
        System.out.println("AutoEcologyMiningWindowCheck passed");
    }

    private static void checkRule(AutoEcologyRules.Rule rule, int delay) {
        var rules = new AutoEcologyRules();
        var met = new AutoEcologyRules.Facts(EnumSet.of(rule), false, false);
        var empty = new AutoEcologyRules.Facts(EnumSet.noneOf(AutoEcologyRules.Rule.class), false, false);
        for (int now = 0; now <= delay; now+=2) {
            check(AutoEcologyMiningWindow.active(now,.01f));
            check((rules.choose(met,now,(id,snow)->id,false)!=null) == (now==delay));
        }
        rules.interrupted();
        check(rules.choose(met,100,(id,snow)->id,false)==null);
        rules.choose(empty,102,(id,snow)->id,false);
        check(rules.choose(met,100+delay,(id,snow)->id,false)==null);
    }

    private static void check(boolean ok) { if (!ok) throw new AssertionError("mining time/continuity"); }
}

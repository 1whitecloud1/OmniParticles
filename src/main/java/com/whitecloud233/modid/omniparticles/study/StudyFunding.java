package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import com.whitecloud233.modid.omniparticles.elements.Surplus;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import net.minecraft.server.level.ServerPlayer;

/** Quotes are snapshots. A preview cannot reserve funds, shorten a running timer or pay twice. */
final class StudyFunding {
    record Bill(int mass, int cost, int stage, int afterStage, int cooldown, boolean demo) {}
    private StudyFunding() {}

    static Bill quote(ServerPlayer p, int mass, int cost, StudyPath path) {
        boolean demo = StudyProgress.demo(p);
        int delay = 0;
        if (path != null) {
            delay = Tuning.ticks(p,"awake."+path.id(),StudyPath.COOLDOWN_SECONDS*20);
            if (delay < 0) { StudyMessages.tell(p,"disabled"); return null; }
            int left = remaining(p,"awake",demo);
            if (left > 0) { StudyMessages.tell(p,"cooldown",(left+19)/20); return null; }
        }
        if (demo) { mass = 0; cost = 0; }
        int balance = ElementSurplus.balance(p);
        if (mass > MorphResources.mass(p)) { StudyMessages.tell(p,"mass",mass-MorphResources.mass(p)); return null; }
        if (cost > balance) { StudyMessages.tell(p,"surplus",cost-balance); return null; }
        return new Bill(mass,cost,ElementSurplus.stage(p),new Surplus(balance-cost,0).stage(),delay,demo);
    }

    static boolean pay(ServerPlayer p, Bill bill) {
        if (bill.demo != StudyProgress.demo(p) || !MorphResources.spend(p,bill.mass)) return false;
        if (ElementSurplus.spend(p,bill.cost)) return true;
        MorphResources.refund(p,bill.mass);
        return false;
    }

    private static String key(String action, boolean demo) {
        return "omniparticles:study_" + (demo ? "demo_" : "") + action;
    }
    static int remaining(ServerPlayer p, String action, boolean demo) {
        String key = key(action,demo);
        long ticks = PlayerRecords.read(p).getLong(key) - p.level().getGameTime();
        return (int)Math.min(6000, Math.max(0,ticks));
    }
    static void start(ServerPlayer p, String action, int ticks, boolean demo) {
        PlayerRecords.edit(p).putLong(key(action,demo),p.level().getGameTime()+Math.max(0,ticks));
    }
}

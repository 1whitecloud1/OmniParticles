package com.whitecloud233.modid.omniparticles.study;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Gameplay receipts only. A packet may request an action, never a fact or an upgrade. */
public final class StudyFacts {
    private static final Map<ServerPlayer, Experiments> RUNS = new WeakHashMap<>();
    private StudyFacts() {}

    static void clear(ServerPlayer p) { RUNS.remove(p); }
    public static void reset(ServerPlayer p, String path) {
        var run = RUNS.get(p);
        if (run != null) run.reset(StudyPath.find(path));
    }
    static Experiments.Progress progress(ServerPlayer p, StudyPath path) {
        var run = RUNS.get(p);
        return run == null ? Experiments.Progress.EMPTY : run.progress(path, StudyProgress.rank(p, path.id()), p.level().getGameTime());
    }
    public static int step(ServerPlayer p, String path) { return progress(p, StudyPath.find(path)).step(); }
    public static void record(ServerPlayer p, String event) { object(p, event, ""); }
    public static void object(ServerPlayer p, String event, String id) {
        accept(p, new Experiments.Fact(event, id, "", p.position(), null, false));
    }
    public static void at(ServerPlayer p, String event, Vec3 pos) {
        accept(p, new Experiments.Fact(event, "", "", pos, null, false));
    }
    public static void trait(ServerPlayer p, String event, String trait) {
        accept(p, new Experiments.Fact(event, "", trait, p.position(), null, false));
    }
    static void combat(ServerPlayer p, String event, String actor, String weapon, Vec3 direction, boolean practice) {
        accept(p, new Experiments.Fact(event, actor, weapon, p.position(), direction, practice));
    }
    private static void accept(ServerPlayer p, Experiments.Fact fact) {
        if (!StudyProgress.active(p) || StudyProgress.demo(p)) return;
        long now = p.level().getGameTime();
        var run = RUNS.computeIfAbsent(p, ignored -> new Experiments());
        for (var path : StudyPath.values()) {
            int rank = StudyProgress.rank(p, path.id());
            if (!path.course(rank).contains(fact.event())) continue;
            if (run.accept(path, rank, StudyProgress.main(p).equals(path.id()), fact, now)) {
                StudyProgress.advance(p, path, rank + 1);
            }
        }
    }
}

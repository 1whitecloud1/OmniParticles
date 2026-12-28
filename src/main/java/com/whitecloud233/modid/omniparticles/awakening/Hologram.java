package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Four virtual bodies. Replays share a per-target volley cap and the issuing attack's element. */
final class Hologram extends FieldCombat {
    private record Memory(long at, Vec3 from, Vec3 to) {}
    private record Volley(ElementBeat beat, Map<LivingEntity, Integer> paid) {}
    private record Shot(long at, Vec3 from, Vec3 to, Volley volley) {}
    private record Choice(double aimed, double clearance, double alignment, Vec3 pos) {
        boolean betterThan(Choice other) {
            if (other == null || aimed != other.aimed) return other == null || aimed > other.aimed;
            if (clearance != other.clearance) return clearance > other.clearance;
            return alignment > other.alignment;
        }
    }
    private final List<Shot> pending = new ArrayList<>();
    private final List<Memory> history = new ArrayList<>(2);
    private List<Vec3> merging = List.of(), exchange = List.of(), nodes = List.of();
    private Vec3 heading;
    private LivingEntity prey, swingTarget;
    private long lastSwing = -1, swingTick = -1;

    Hologram(ServerPlayer p, int stage) {
        super(p, "echo", stage, true);
        heading = forward();
    }

    private List<Vec3> selves() {
        if (!merging.isEmpty()) return merging;
        var result = new ArrayList<Vec3>(4);
        double t = age() / 20., x = heading.x, z = heading.z;
        for (int i = 0; i < 4; i++) {
            double lateral = (i % 2 == 0 ? -1 : 1) * (i < 2 ? 1.36 : 2.52) + .04 * Math.sin(1.1 * t + i);
            double ahead = (i < 2 ? .20 : .92) + .05 * Math.cos(.9 * t + 2 * i);
            result.add(p.position().add(z * lateral + x * ahead, 0, z * ahead - x * lateral));
        }
        return result;
    }

    @Override List<Vec3> points(String phase) {
        if (phase.equals("primary")) return exchange;
        var result = new ArrayList<>(selves());
        if (can(prey)) result.add(prey.position());
        result.addAll(nodes);
        return result;
    }

    private void repeat(Vec3 end, Volley volley) {
        int index = 0;
        for (Vec3 at : selves()) {
            Vec3 start = at.add(0, 1.2, 0);
            pending.add(new Shot(now() + CastClock.echoDelay(index++), start,
                    start.add(end.subtract(start).normalize().scale(18)), volley));
        }
    }

    @Override double basicReach() { return 5; }

    @Override Vec3 basic() {
        heading = forward();
        Vec3 end = targets.rayEnd(5);
        var victims = melee(end, 5, 1.48);
        for (int i = 0; i < Math.min(victims.size(), 3); ++i) {
            var actor = victims.get(i);
            if (hit(actor, 6) && feedback.count() == 1) {
                prey = actor;
                clock.comboUntil(now() + 50);
            }
        }
        if (feedback.first() != null) end = feedback.first();
        if (history.size() == 2) history.remove(0);
        history.add(new Memory(now(), p.getEyePosition(), end));
        return end;
    }

    @Override boolean secondary() {
        heading = forward();
        history.removeIf(m -> now() - m.at >= 50);
        Volley volley = new Volley(beat(), new HashMap<>());
        if (history.isEmpty()) {
            var aim = targets.focus(16);
            goal = aim.actor() == null ? aim.point() : aim.point().add(0, .9, 0);
            repeat(goal, volley);
            return true;
        }
        goal = history.get(history.size() - 1).to;
        for (var memory : history) {
            Vec3 eye = p.getEyePosition();
            if (eye.distanceToSqr(memory.from) > 256 || !CombatWorld.clear(p, eye, memory.from)) continue;
            feedback.line(memory.from, memory.to);
            long delay = Math.min(10, memory.at - history.get(0).at);
            int i = 0;
            for (var body : selves()) {
                Vec3 offset = body.subtract(p.position()).normalize().scale(.45);
                pending.add(new Shot(now() + delay + CastClock.echoDelay(i++), memory.from.add(offset), memory.to, volley));
            }
        }
        return true;
    }

    void swing(LivingEntity actor) {
        swingTarget = actor;
        swingTick = now();
    }

    void ordinary(LivingEntity victim) {
        if (victim != swingTarget || now() != swingTick || clock.finishing() || now() == lastSwing || !can(victim)) return;
        swingTarget = null;
        lastSwing = now();
        heading = forward();
        goal = victim.position();
        repeat(victim.getEyePosition(), null);
        emit("repeat");
    }

    @Override void update(int age) {
        if (!clock.combo(now()) && !clock.finishing()) prey = null;
        history.removeIf(m -> now() - m.at >= 50);
        for (var it = pending.iterator(); it.hasNext();) {
            Shot shot = it.next();
            if (now() < shot.at) continue;
            it.remove();
            for (var a : targets.along(shot.from, shot.to, .78, 18)) {
                if (shot.volley == null) { hit(a, 4); continue; }
                int paid = shot.volley.paid.getOrDefault(a, 0);
                int cost = Math.min(4, 22 - paid);
                if (cost <= 0 || !hit(a, cost, shot.volley.beat)) continue;
                shot.volley.paid.put(a, paid + cost);
                feedback.line(shot.from, CombatWorld.center(a));
                clock.comboUntil(now() + 50);
                prey = a;
            }
        }
    }

    private LivingEntity chooseTarget() {
        var a = targets.focus(16).actor();
        if (a == null && clock.combo(now()) && can(prey) && prey.distanceToSqr(p) <= 256) a = prey;
        return a;
    }

    private Choice destination(List<Vec3> starts) {
        var enemies = targets.nearby(p.position(), 16);
        Choice best = null;
        for (Vec3 candidate : starts) {
            Vec3 at = CastTravel.safe(p, candidate, 16);
            if (at == null) continue;
            double alignment = p.getLookAngle().dot(at.add(0, 1.3, 0).subtract(p.getEyePosition()).normalize());
            double clearance = 256;
            for (var enemy : enemies) clearance = Math.min(clearance, enemy.distanceToSqr(at));
            Choice current = new Choice(alignment > .93 ? alignment : 0, clearance, alignment, at);
            if (current.betterThan(best)) best = current;
        }
        return best;
    }

    @Override boolean primary() {
        heading = forward();
        var starts = selves();
        Choice best = destination(starts);
        if (best == null) return false;
        var actor = chooseTarget();
        boolean detonate = actor == prey && clock.combo(now());
        if (!CastTravel.place(p, p, best.pos)) return false;
        var crossed = new LinkedHashSet<LivingEntity>();
        for (var m : history) {
            if (now() - m.at < 50 && m.from.distanceToSqr(p.getEyePosition()) <= 256
                    && targets.cut(m.to, m.from, 1.15, crossed)) feedback.line(m.to, m.from);
        }
        history.clear();
        goal = best.pos;
        exchange = new ArrayList<>(starts);
        clock.comboUntil(0);
        prey = null;
        if (can(actor)) {
            exchange.add(actor.position());
            feedback.heavy = true;
            for (Vec3 start : starts) {
                Vec3 eye = start.add(0, 1.2, 0);
                if (can(actor) && targets.seen(actor, eye, 18) && hit(actor, detonate ? 14 : 6)) {
                    feedback.line(eye, CombatWorld.center(actor));
                    detonate = false;
                }
            }
            if (feedback.count() > 0) interrupt(actor, 12);
        } else for (var a : targets.nearby(goal, 4)) {
            crossed.remove(a);
            hit(a, 14);
        }
        crossed.remove(actor);
        for (var a : crossed) hit(a, 9);
        return true;
    }

    @Override void prepare() {
        heading = forward();
        merging = selves();
        nodes = history.stream().filter(m -> now() - m.at < 50).map(Memory::from).toList();
        history.clear();
        prey = chooseTarget();
        if (prey == null) prey = targets.nearby(p.position(), 12).stream().findFirst().orElse(null);
        goal = prey == null ? p.position() : prey.position();
    }

    @Override void windup(int elapsed) {
        for (int i = 0; i < 4; i++) {
            if (elapsed != CastClock.beat(5 + 5 * i)) continue;
            Vec3 eye = merging.get(i).add(0, 1.2, 0);
            for (var a : targets.nearby(goal, 4)) if (targets.seen(a, eye, 20) && hit(a, 7))
                feedback.line(eye, CombatWorld.center(a));
        }
    }

    @Override void settle() {
        if (p.distanceToSqr(goal) > .25) {
            Vec3 at = CastTravel.safe(p, goal, 16);
            goal = at != null && CastTravel.place(p, p, at) ? at : p.position();
        }
        var center = targets.nearby(goal, 6);
        var pierced = new LinkedHashSet<LivingEntity>();
        var sources = new ArrayList<>(merging);
        sources.addAll(nodes);
        for (var from : sources) targets.cut(from.add(0, .9, 0), goal.add(0, .9, 0), 1.05, pierced);
        pierced.removeAll(center);
        for (var a : pierced) hit(a, 26, null);
        feedback.heavy = true;
        for (var a : center) hit(a, 48);
        merging = nodes = List.of();
        prey = null;
        clock.comboUntil(0);
    }
}

package com.whitecloud233.modid.omniparticles.awakening;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static com.whitecloud233.modid.omniparticles.awakening.CastTargets.onLine;

/** A teleport seal and field nodes. Lift, tilt and slam are mutually exclusive per actor. */
final class Lattice extends CaptureField {
    private record Lift(Vec3 last, double top, long until) {}
    private final Map<LivingEntity, Lift> raised = new LinkedHashMap<>();
    private final Map<LivingEntity, LatticeTilt> tilts = new LinkedHashMap<>();
    private final List<Vec3> nodes = new ArrayList<>(), pairs = new ArrayList<>();
    private List<Vec3> finishTargets = List.of();
    private LivingEntity placing;
    private int turn = -1;

    Lattice(ServerPlayer p, int stage) { super(p, "law", stage, false, 16, 24); }

    boolean seals(LivingEntity a) {
        return a != placing && live() && a.distanceToSqr(p) <= 256 && can(a);
    }

    private boolean place(LivingEntity a, Vec3 at) {
        placing = a;
        try { return CastTravel.place(p, a, at); }
        finally { placing = null; }
    }

    @Override void captured(Vec3 point) {
        Vec3 delta = point.subtract(p.position()).scale(.5);
        nodes.add(p.position().add(2 * Math.rint(delta.x), 2 * Math.rint(delta.y), 2 * Math.rint(delta.z)));
        load = nodes.size();
    }

    @Override List<Vec3> points(String phase) {
        return switch (phase) {
            case "primary" -> List.of();
            case "secondary" -> pairs;
            case "finish" -> finishTargets;
            default -> nodes;
        };
    }

    private void lift(LivingEntity actor, int extra, long until) {
        if (!mobile(actor) || !targets.eligible(actor, false)) return;
        tilts.remove(actor);
        Vec3 pos = actor.position();
        Lift previous = raised.get(actor);
        double top = Math.max(pos.y, previous == null ? pos.y : previous.top);
        raised.put(actor, new Lift(pos, Math.min(top + extra, p.getY() + 8), until));
        clock.comboUntil(until);
    }

    @Override void update(int age) {
        if (age % 2 == 0) scan();
        tilts.entrySet().removeIf(entry -> !advance(entry.getKey(), entry.getValue()));
        long latest = 0;
        var it = raised.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var a = entry.getKey();
            var lift = entry.getValue();
            if (now() >= lift.until || !mobile(a) || a.distanceToSqr(lift.last) > 4 || a.distanceToSqr(p) > 400) {
                it.remove();
                continue;
            }
            double top = lift.top;
            Vec3 pos = a.position();
            if (pos.y < top) {
                Vec3 target = pos.add(0, Math.min(CastClock.steps(age), top - pos.y), 0);
                Vec3 end = CastTravel.sweep(p, a, target);
                if (!end.equals(target)) top = end.y;
                if (!pos.equals(end) && !place(a, end)) { it.remove(); continue; }
                pos = end;
            }
            CastTravel.velocity(a, Vec3.ZERO);
            entry.setValue(new Lift(pos, top, lift.until));
            latest = Math.max(latest, lift.until);
        }
        clock.comboUntil(latest);
        seek(age, 36, 1.75, 3.25, 18);
    }

    private boolean advance(LivingEntity a, LatticeTilt tilt) {
        if (!mobile(a) || a.distanceToSqr(tilt.last) > 4) return false;
        int age = (int)(now() - tilt.start);
        Vec3 target = tilt.point(age);
        Vec3 end = CastTravel.sweep(p, a, target);
        if (!end.equals(target) && age < LatticeTilt.CONTACT) {
            target = new Vec3(target.x, tilt.home.y, target.z);
            end = CastTravel.sweep(p, a, target);
        }
        boolean blocked = !end.equals(target);
        if (blocked && age > LatticeTilt.RETURN) return false;
        if (blocked && end.y > tilt.home.y)
            end = CastTravel.sweepFrom(p, a, end, new Vec3(end.x, tilt.home.y, end.z));
        if (a.distanceToSqr(end) > .0001 && !place(a, end)) return false;
        CastTravel.velocity(a, Vec3.ZERO);
        if (tilt.advance(age, end, blocked) && hit(a, 16, tilt.beat)) {
            feedback.heavy = true;
            feedback.line(tilt.launch.add(0, .85, 0), end.add(0, .85, 0));
        }
        return age < LatticeTilt.END;
    }

    @Override double basicReach() { return 14; }

    @Override Vec3 basic() {
        Vec3 start = p.getEyePosition(), end = targets.rayEnd(14);
        var victims = melee(end, 14, 1.5);
        for (var a : raised.keySet()) {
            if (!victims.contains(a) && can(a) && targets.seen(a, start, 17)
                    && onLine(new Vec3(a.getX(), start.y, a.getZ()), start, end, 1.75)) victims.add(a);
        }
        for (int i = 0; i < Math.min(5, victims.size()); ++i) {
            var a = victims.get(i);
            if (hit(a, 7)) {
                lift(a, 2, now() + 30);
                interrupt(a, 12);
            }
        }
        return feedback.first() == null ? end : feedback.first();
    }

    @Override boolean primary() {
        turn = -turn;
        feedback.hand = turn;
        Vec3 ahead = forward(), axis = new Vec3(-ahead.z, 0, ahead.x).scale(turn);
        goal = p.position().add(axis.scale(LatticeTilt.FACE));
        for (var a : targets.nearby(p.position(), 16)) {
            if (!mobile(a)) {
                if (hit(a, a instanceof Player ? 16 : 22)) interrupt(a, 15);
                continue;
            }
            interrupt(a, 30);
            raised.remove(a);
            tilts.put(a, new LatticeTilt(now(), p.position(), axis, a.position(), tilts.get(a), beat()));
        }
        return true;
    }

    private void slam(int power, List<LivingEntity> actors, boolean plate) {
        feedback.heavy = true;
        Vec3 eye = p.getEyePosition();
        goal = plate ? targets.rayEnd(13) : p.position();
        if (plate) feedback.line(eye, goal);
        var impacts = new ArrayList<Vec3>(4);
        var paid = new HashSet<>(raised.keySet());
        for (var a : actors) {
            if (plate && !onLine(a.position().add(0, .9, 0), eye, goal, 2.35)) continue;
            double height = 0;
            Vec3 pos = a.position();
            if (mobile(a)) {
                Vec3 below = pos.add(0, -10, 0);
                Vec3 end = CastTravel.sweep(p, a, below);
                if (!end.equals(below) && pos.y - end.y > .05 && place(a, end)) height = Math.min(8, pos.y - end.y);
                CastTravel.velocity(a, new Vec3(0, -.8, 0));
            }
            if (!hit(a, power + Math.round(4 * height))) continue;
            interrupt(a, 18);
            if (height > 0) {
                feedback.line(pos.add(0, .85, 0), a.position().add(0, .15, 0));
                paid.add(a);
                if (height >= 3.5 && impacts.size() < 4) impacts.add(a.position());
            }
        }
        for (var point : impacts) for (var a : targets.nearby(point, 3.5)) {
            if (!paid.contains(a) && targets.seen(a, goal.add(0, .9, 0), 20) && hit(a, 8, null)) {
                paid.add(a);
                shove(a, point, .34, .23);
            }
        }
        raised.clear();
        tilts.clear();
        clock.comboUntil(0);
    }

    @Override boolean secondary() {
        var actors = targets.nearby(p.position(), 16);
        slam(14, actors, raised.isEmpty() && tilts.isEmpty());
        pairs.clear();
        for (Vec3 point : nodes) {
            var target = actors.stream().filter(this::can).min(Comparator.comparingDouble(a -> a.distanceToSqr(point))).orElse(null);
            if (target == null) continue;
            missiles.add(new Missile(point, target, 22));
            if (pairs.size() < 16) {
                pairs.add(point);
                pairs.add(target.getEyePosition());
            }
        }
        nodes.clear();
        load = 0;
        return true;
    }

    @Override void prepare() {
        tilts.clear();
        goal = p.position().add(forward().scale(7.2));
        var actors = targets.nearby(p.position(), 16);
        finishTargets = actors.stream().limit(8).map(LivingEntity::getEyePosition).toList();
        for (var a : actors) lift(a, 6, now() + CastClock.ticks(20));
    }

    @Override void settle() {
        slam(42, targets.nearby(p.position(), 16), false);
        finishTargets = List.of();
    }
}

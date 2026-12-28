package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Alternating punches, magnetic pins and a six-step collision lane. */
final class Gauntlet extends FieldCombat {
    private record Throw(LivingEntity actor, Vec3 last, Vec3 axis, int left, Set<LivingEntity> paid) {}
    private record Pin(Vec3 point, long until) {}
    private final List<Pin> pins = new ArrayList<>(4);
    private long expires;
    private Throw thrown;

    Gauntlet(ServerPlayer p, int stage) { super(p, "arms", stage, false); }

    @Override List<AwakeningFx.Trace> traces() {
        return pins.stream().filter(pin -> pin.until > now())
                .map(pin -> new AwakeningFx.Trace(pin.point, pin.point, (int)(pin.until - now()))).toList();
    }

    private void pin(Vec3 at) {
        pins.removeIf(pin -> pin.until <= now() || pin.point.distanceToSqr(at) <= .25);
        if (pins.size() >= 4) pins.remove(0);
        pins.add(new Pin(at, now() + 60));
    }

    private void recall(Vec3 start) {
        var paid = new HashSet<LivingEntity>();
        for (var pin : pins) {
            Vec3 at = pin.point;
            if (now() >= pin.until || start.distanceToSqr(at) > 324 || !CombatWorld.clear(p, start, at)) continue;
            feedback.line(start, at);
            var victims = new LinkedHashSet<>(targets.along(start, at, .95, 20));
            victims.addAll(targets.nearby(at, 2.6));
            for (var actor : victims) {
                if (!paid.contains(actor) && targets.seen(actor, start, 20) && hit(actor, 7)) {
                    paid.add(actor);
                    shove(actor, start, -.72, .13);
                }
            }
            ground(at);
        }
        pins.clear();
    }

    @Override double basicReach() { return load == 2 && now() < expires ? 8 : 5; }

    @Override Vec3 basic() {
        if (now() >= expires) load = 0;
        boolean heavy = feedback.heavy = load == 2;
        Vec3 end = targets.rayEnd(basicReach()), start = p.getEyePosition();
        var victims = melee(end, basicReach(), heavy ? 2 : 1.2);
        for (int i = 0; i < Math.min(heavy ? 3 : 1, victims.size()); i++) {
            var a = victims.get(i);
            Vec3 point = a.position().add(0, .9, 0);
            if (hit(a, heavy ? 16 : 8)) {
                pin(point);
                interrupt(a, heavy ? 7 : 3);
                shove(a, start, heavy ? .38 : .08, heavy ? .17 : .05);
            }
        }
        load = feedback.count() == 0 ? 0 : (load + 1) % 3;
        expires = now() + 20;
        clock.comboUntil(load == 2 ? expires : 0);
        return heavy || feedback.first() == null ? end : feedback.first();
    }

    @Override boolean secondary() {
        pins.removeIf(pin -> now() >= pin.until);
        if (!pins.isEmpty()) {
            goal = pins.get(pins.size() - 1).point;
            recall(p.getEyePosition());
            return true;
        }
        goal = targets.rayEnd(16);
        var victims = melee(goal, 16, .82);
        if (!victims.isEmpty() && hit(victims.get(0), 12)) {
            goal = feedback.first();
            pin(goal);
        }
        ground(goal);
        return true;
    }

    @Override boolean primary() {
        feedback.heavy = true;
        goal = targets.rayEnd(7);
        var victims = melee(goal, 7, 1.65);
        if (victims.isEmpty()) return true;
        var a = victims.get(0);
        goal = a.position();
        if (hit(a, 24)) {
            interrupt(a, 10);
            if (mobile(a) && !displaced(a)) thrown = new Throw(a, goal, forward(), 6, new HashSet<>(Set.of(a)));
        }
        return true;
    }

    @Override void update(int age) {
        if (now() >= expires) load = 0;
        for (int i = 0; i < CastClock.steps(age) && thrown != null; i++) advance(thrown);
    }

    private void advance(Throw lane) {
        thrown = null;
        var actor = lane.actor;
        if (!mobile(actor) || actor.distanceToSqr(lane.last) > 4) return;
        Vec3 pos = actor.position(), target = pos.add(lane.axis.scale(1.35));
        Vec3 end = CastTravel.sweep(p, actor, target);
        if (!CastTravel.place(p, actor, end)) return;
        feedback.heavy = true;
        for (var a : targets.nearby(end, 1.65)) {
            if (!lane.paid.contains(a) && hit(a, 18)) {
                lane.paid.add(a);
                interrupt(a, 12);
                shove(a, pos, .7, .28);
            }
        }
        if (!end.equals(target)) {
            if (hit(actor, 12)) pin(end.add(0, .9, 0));
        } else if (lane.left > 1) thrown = new Throw(actor, end, lane.axis, lane.left - 1, lane.paid);
        else shove(actor, pos, .44, .22);
    }

    @Override void prepare() {
        goal = targets.ray(14, 0, false).point();
        if (Math.abs(goal.y - p.getEyeY()) < .1) goal = goal.add(0, -1, 0);
    }

    @Override void windup(int elapsed) {
        if (elapsed == 5) recall(p.getEyePosition());
        if (elapsed != 1 && elapsed != 3 && elapsed != 5) return;
        feedback.hand = elapsed == 3 ? 1 : -1;
        for (var a : targets.nearby(goal, 8)) if (hit(a, 10)) {
            interrupt(a, 5);
            shove(a, goal, -.26, .06);
        }
    }

    @Override void settle() {
        feedback.heavy = true;
        feedback.hand = 1;
        for (var a : targets.nearby(goal, 9)) if (hit(a, 44)) shove(a, goal, 1.08, .62);
        load = 0;
        clock.comboUntil(0);
    }
}

package com.whitecloud233.modid.omniparticles.awakening;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Each outward dash leaves a lane. Reversals and the finisher reuse only unexpired geometry. */
final class StarRiver extends FieldCombat {
    private record Lane(Vec3 start, Vec3 end) {}
    private final List<Lane> lanes = new ArrayList<>(2);
    private Lane closing;
    private Vec3 previous;
    private long previousAt, speedAt, traceUntil, bladeUntil;
    private List<LivingEntity> pursuit = List.of();

    StarRiver(ServerPlayer p, int stage) { super(p, "motion", stage, false); }

    boolean dodge(boolean projectile) {
        if (!projectile) return true;
        if (p.getRandom().nextFloat() >= .65f) return false;
        split = now() + CastClock.ticks(10);
        emit("live");
        return true;
    }

    @Override List<AwakeningFx.Trace> traces() {
        int left = (int)(traceUntil - now());
        return left <= 0 ? List.of() : lanes.stream().map(l -> new AwakeningFx.Trace(l.start, l.end, left)).toList();
    }

    private void reset() {
        lanes.clear();
        traceUntil = 0;
        clock.comboUntil(0);
    }

    @Override void update(int age) {
        if (now() >= traceUntil && !lanes.isEmpty()) reset();
        if (now() >= bladeUntil) load = 0;
        if (age % 2 == 0) {
            if (p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            Vec3 v = p.getDeltaMovement();
            if (v.y < -.055 && !CastTravel.fits(p, p, p.position().add(forward().scale(.45))))
                CastTravel.velocity(p, new Vec3(v.x, -.055, v.z));
        }
        if (now() >= speedAt) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20, 3, false, false));
            speedAt = now() + 16;
        }
    }

    @Override double basicReach() { return load == 2 && now() < bladeUntil ? 11 : 5; }

    @Override Vec3 basic() {
        if (now() >= bladeUntil) load = 0;
        feedback.heavy = load == 2;
        Vec3 pos = p.position(), end = targets.rayEnd(basicReach());
        var victims = new LinkedHashSet<>(melee(end, basicReach(), 1.75));
        if (previous != null && now() - previousAt <= 10 && previous.distanceToSqr(pos) <= 64)
            targets.cut(previous.add(0, .9, 0), pos.add(0, .9, 0), 1.8, victims);
        previous = pos;
        previousAt = now();
        for (var a : victims) if (hit(a, feedback.heavy ? 15 : 9)) interrupt(a, feedback.heavy ? 9 : 4);
        load = feedback.count() == 0 ? 0 : (load + 1) % 3;
        bladeUntil = now() + 28;
        return feedback.heavy || feedback.first() == null ? end : feedback.first();
    }

    private Vec3 destination(Vec3 origin) {
        Vec3 aim = p.getLookAngle();
        Vec3 start = aim.y < 0 ? p.getEyePosition() : origin;
        double span = aim.y < 0 ? start.distanceTo(targets.rayEnd(13)) : 13;
        Vec3 last = origin;
        for (int i = 1; i <= 26; i++) {
            double distance = Math.min(span, i * .5);
            Vec3 at = start.add(aim.scale(distance));
            if (aim.y < 0) at = new Vec3(at.x, Math.min(origin.y, at.y), at.z);
            if (!CastTravel.fits(p, p, at)) break;
            last = at;
            if (distance >= span) break;
        }
        return last;
    }

    private boolean slash(Vec3 to, int power, Set<LivingEntity> paid) {
        Vec3 from = p.position();
        if (from.distanceToSqr(to) > 256 || from.distanceToSqr(to) < .001
                || !CastTravel.sweep(p, p, to).equals(to) || !CastTravel.place(p, p, to)) return false;
        previous = null;
        split = now() + 4;
        var victims = new LinkedHashSet<LivingEntity>();
        targets.cut(from.add(0, .8, 0), to.add(0, .8, 0), 1.85, victims);
        for (var a : victims) if ((paid == null || !paid.contains(a)) && hit(a, power)) {
            interrupt(a, 10);
            if (paid != null) paid.add(a);
        }
        feedback.line(from.add(0, .35, 0), to.add(0, .35, 0));
        goal = to;
        ground(to);
        return true;
    }

    @Override boolean secondary() {
        Vec3 from = p.position();
        if (!slash(destination(from), 18, null)) return false;
        if (!clock.combo(now()) || lanes.size() >= 2 || lanes.get(0).end.distanceToSqr(from) > 9) reset();
        lanes.add(new Lane(from, goal));
        traceUntil = now() + 60;
        clock.comboUntil(traceUntil);
        if (lanes.size() == 1) clock.followUpDash(now());
        return true;
    }

    @Override boolean primary() {
        feedback.heavy = true;
        if (clock.combo(now()) && !lanes.isEmpty()) {
            var paid = new HashSet<LivingEntity>();
            for (int i = lanes.size() - 1; i >= 0; --i) {
                if (!slash(lanes.get(i).start, 25, paid)) {
                    reset();
                    return feedback.hasLines();
                }
            }
            clock.comboUntil(0);
            traceUntil = now() + CastClock.ticks(35);
            return true;
        }
        if (!slash(destination(p.position()), 18, null)) return false;
        reset();
        return true;
    }

    @Override void prepare() {
        closing = null;
        if (lanes.size() == 2 && traceUntil > now()) {
            Vec3 a = lanes.get(0).start, b = lanes.get(0).end, c = lanes.get(1).end;
            if (Math.abs(b.subtract(a).cross(c.subtract(a)).y) > 2) closing = new Lane(a, c);
        }
        reset();
        pursuit = targets.nearby(p.position(), 12).stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(3).toList();
        goal = pursuit.isEmpty() ? p.position() : pursuit.get(0).position();
    }

    @Override List<Vec3> points(String phase) { return pursuit.stream().map(LivingEntity::position).toList(); }

    @Override void windup(int elapsed) {
        if (pursuit.isEmpty() || (elapsed != 1 && elapsed != 3 && elapsed != 5)) return;
        var a = pursuit.get((elapsed / 2) % pursuit.size());
        Vec3 pos = p.position();
        if (!can(a) || !targets.seen(a, pos.add(0, .8, 0), 14)) return;
        slash(a.position().add(a.position().subtract(pos).normalize().scale(1.75)), 14, null);
    }

    @Override void settle() {
        pursuit = List.of();
        goal = p.position();
        feedback.heavy = true;
        var victims = new LinkedHashSet<>(targets.nearby(goal, 6));
        if (closing != null) {
            Vec3 start = closing.start.add(0, .8, 0), end = closing.end.add(0, .8, 0);
            if (targets.cut(start, end, 1.5, victims)) feedback.line(start, end);
            closing = null;
        }
        for (var a : victims) if (hit(a, 36)) shove(a, goal, .36, .32);
    }
}

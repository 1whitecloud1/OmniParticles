package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import java.util.LinkedHashSet;
import net.minecraft.world.entity.LivingEntity;
import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Three independently timed cores. Connecting edges grant a ward refill on entry, not every tick. */
final class Construction extends CaptureField {
    private static final Set<net.minecraft.core.Holder<MobEffect>> HARMFUL = Set.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.WEAKNESS,
            MobEffects.HUNGER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.DIG_SLOWDOWN, MobEffects.CONFUSION,
            MobEffects.BLINDNESS, MobEffects.DARKNESS, MobEffects.LEVITATION);
    private record Core(Vec3 base, long start) {
        Vec3 muzzle() { return base.add(0, 1.7, 0); }
    }
    private final List<Core> cores = new ArrayList<>();
    private Set<UUID> walls = Set.of();
    private long lastCapture = -1;
    private LivingEntity focused, priority;
    private long prioritizeUntil;

    Construction(ServerPlayer p, int stage) {
        super(p, "craft", stage, true, 14, 30);
        ward = new Ward(p, 20);
        refresh(0);
    }

    @Override boolean open() { return super.open() && !clock.finishing(); }
    @Override void captured(Vec3 point) {
        // Absorption isn't a core or a bolt. Keep it out of the ordered anchor payload.
        if (lastCapture != now()) emit("strike", p.position(), point);
        lastCapture = now();
    }

    @Override List<Vec3> points(String phase) {
        var result = new ArrayList<Vec3>();
        for (Core c : cores) result.add(c.base);
        for (var bolt : missiles) result.add(bolt.at());
        return result;
    }

    private boolean friend(ServerPlayer actor) {
        return actor.isAlive() && !actor.isSpectator() && !actor.isRemoved() && PlayerRelations.friendly(p, actor);
    }

    private void refresh(int age) {
        for (var actor : world.players()) if (actor.distanceToSqr(p) <= 196 && friend(actor))
            ward.fill(actor, age % 40 == 0 ? 2 : 0);
    }

    private void links() {
        Set<UUID> inside = new HashSet<>();
        for (int i = 0; i < cores.size(); i++) for (int j = i + 1; j < cores.size(); j++) {
            Vec3 a = cores.get(i).base, b = cores.get(j).base;
            if (a.distanceToSqr(b) > 48 * 48 || !CombatWorld.clear(p, a.add(0, .9, 0), b.add(0, .9, 0))) continue;
            for (var enemy : targets.along(a, b, 1.45, 50))
                enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false));
            for (var actor : world.players()) {
                if (!friend(actor) || !CastTargets.onLine(actor.position().add(0, .9, 0), a, b, 1.55)
                        || !inside.add(actor.getUUID()) || walls.contains(actor.getUUID())) continue;
                ward.fill(actor, 20);
                actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, false, false));
            }
        }
        walls = inside;
    }

    private void launch(Core core) {
        Vec3 at = core.muzzle();
        var actors = new ArrayList<>(targets.nearby(core.base, 14).stream().filter(a -> targets.seen(a, at, 16)).limit(3).toList());
        if (now() < prioritizeUntil && can(priority) && targets.seen(priority, at, 16)) {
            actors.remove(priority);
            actors.add(0, priority);
        }
        if (actors.isEmpty()) return;
        for (int i = 0; i < 3; i++) missiles.add(new Missile(at.add((i - 1) * .32, 0, 0), actors.get(i % actors.size()), 18));
    }

    @Override void update(int age) {
        if (age % 2 == 0) {
            scan();
            if (cores.size() > 1) links();
        }
        if (age % 8 == 0) refresh(age);
        for (Core core : cores) {
            long elapsed = now() - core.start;
            if (elapsed > 0 && elapsed % 30 == 0) launch(core);
        }
        seek(age, 25, 1.5, 2.25, 9);
    }

    @Override boolean needsUpdate(int age) { return !missiles.isEmpty() && age % 2 == 0; }

    @Override boolean primary() {
        feedback.heavy = true;
        var victims = new LinkedHashSet<LivingEntity>();
        var nodes = cores.stream().map(c -> c.base.add(0, 1, 0)).toList();
        if (nodes.size() < 2) {
            Vec3 start = nodes.isEmpty() ? p.getEyePosition() : nodes.get(0);
            var aim = targets.focus(24);
            var actor = !nodes.isEmpty() && can(focused) && targets.seen(focused, start, 24) ? focused : aim.actor();
            goal = actor == null ? aim.point() : actor.position();
            Vec3 end = actor == null ? goal : goal.add(0, .9, 0);
            if (targets.cut(start, end, 1.2, victims)) {
                feedback.line(start, end);
                if (actor != null && targets.seen(actor, start, 25)) victims.add(actor);
            }
        } else {
            goal = nodes.stream().reduce(Vec3.ZERO, Vec3::add).scale(1. / nodes.size());
            for (int i = 0; i < (nodes.size() == 3 ? 3 : 1); i++) {
                var a = nodes.get(i);
                var b = nodes.get((i + 1) % nodes.size());
                if (!targets.cut(a, b, 1.75, victims)) continue;
                feedback.line(a, b);
                if (nodes.size() == 3) targets.cut(a.lerp(b, .5), goal, 1.75, victims);
            }
        }
        for (var a : victims) if (hit(a, 21 + nodes.size() * 2)) {
            interrupt(a, 10);
            if (beat().triggered(a, Reaction.PIEZOELECTRIC)) {
                priority = a;
                prioritizeUntil = now() + 36;
            }
        }
        return true;
    }

    @Override boolean secondary() {
        Vec3 point = targets.focus(24).point();
        if (point.equals(p.getEyePosition()) || !CombatWorld.clear(p, p.getEyePosition(), point.add(0, .25, 0))) return false;
        goal = point;
        feedback.line(point.add(0, 4, 0), point.add(0, .15, 0));
        if (cores.size() == 3) cores.remove(0);
        cores.add(new Core(goal, now()));
        load = cores.size();
        clock.comboUntil(clock.until);
        for (var a : targets.nearby(point, 3)) hit(a, 14);
        ground(point);
        return true;
    }

    @Override double basicReach() { return 16; }

    @Override Vec3 basic() {
        var shot = targets.ray(16, .42, false);
        var picked = targets.ray(16, 0, true);
        if (picked.target() != null && (shot.target() == null || picked.point().distanceToSqr(p.getEyePosition())
                <= shot.point().distanceToSqr(p.getEyePosition()) + 1)) shot = picked;
        focused = shot.target();
        if (!hit(focused, 6)) return shot.point();
        if (targets.eligible(focused, false)) for (Core core : cores) {
            Vec3 at = core.muzzle();
            if (targets.seen(focused, at, 24)) missiles.add(new Missile(at, focused, 18));
        }
        for (var other : targets.nearby(shot.point(), 5)) {
            if (other != focused && targets.seen(other, shot.point(), 5) && hit(other, 5)) break;
        }
        return shot.point();
    }

    @Override void prepare() {
        var aim = targets.focus(24);
        goal = aim.point();
        if (aim.actor() == null && !cores.isEmpty()) {
            Vec3 center = cores.stream().map(Core::base).reduce(Vec3.ZERO, Vec3::add).scale(1. / cores.size());
            if (p.distanceToSqr(center) <= 576 && CombatWorld.clear(p, p.getEyePosition(), center.add(0, .9, 0)))
                goal = center;
        }
    }

    @Override void windup(int elapsed) {
        if (elapsed != 3 && elapsed != 7 && elapsed != 11) return;
        var actors = targets.nearby(goal, 6);
        for (Core core : cores.isEmpty() ? List.of(new Core(p.position(), now())) : cores) {
            for (int i = 0; i < Math.min(actors.size(), 5); ++i) {
                var a = actors.get(i);
                if (targets.seen(a, core.muzzle(), 25) && hit(a, 4))
                    feedback.line(core.muzzle(), CombatWorld.center(a));
            }
        }
    }

    @Override void settle() {
        feedback.heavy = true;
        for (var a : targets.nearby(goal, 9)) hit(a, 44);
        ward.refresh(now() + 100);
        for (var actor : world.players()) {
            if ((actor.distanceToSqr(goal) <= 81 || actor.distanceToSqr(p) <= 196) && friend(actor)) {
                ward.fill(actor, 20);
                for (var effect : HARMFUL) if (actor.hasEffect(effect)) actor.removeEffect(effect);
            }
        }
    }
}

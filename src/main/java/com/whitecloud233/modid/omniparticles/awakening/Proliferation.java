package com.whitecloud233.modid.omniparticles.awakening;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Claw wounds and the sampled organ have independent expiries. Only a paid pounce can consume either bonus. */
final class Proliferation extends FieldCombat {
    private static final Set<String> RANGED = Set.of("skeleton", "stray", "bogged", "pillager", "witch", "blaze",
            "ghast", "shulker", "drowned");
    private static final Set<String> ARMORED = Set.of("iron_golem", "ravager", "warden", "hoglin", "zoglin",
            "piglin_brute", "guardian");
    private LivingEntity wound, prey;
    private String sample = "";
    private long woundUntil, sampleUntil;

    Proliferation(ServerPlayer p, int stage) {
        super(p, "bio", stage, true);
        ward = new Ward(p, 30);
    }

    static String organ(LivingEntity actor) {
        if (!CastTargets.movable(actor)) return "shell";
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()).getPath();
        return RANGED.contains(name) ? "wing" : ARMORED.contains(name) ? "shell" : "jaw";
    }

    @Override void details(CompoundTag view) {
        if (sampleUntil > now()) {
            view.putString("organ", sample);
            view.putLong("organUntil", sampleUntil);
        }
        if (woundUntil > now()) view.putLong("woundUntil", woundUntil);
    }

    private void nourish() {
        if (feedback.first() == null || !valid()) return;
        float amount = clock.hunting(now()) ? 4 : 2;
        float heal = Math.min(amount, Math.max(0, p.getMaxHealth() - p.getHealth()));
        if (heal > 0) p.heal(heal);
        ward.fill(p, amount - heal);
    }

    @Override double basicReach() { return clock.hunting(now()) ? 6 : 5; }

    @Override Vec3 basic() {
        Vec3 end = targets.rayEnd(basicReach());
        var victims = melee(end, basicReach(), 1.55);
        feedback.heavy = clock.hunting(now());
        for (int i = 0; i < Math.min(3, victims.size()); i++) {
            var a = victims.get(i);
            if (!hit(a, feedback.heavy ? 12 : 9)) continue;
            if (feedback.count() == 1) {
                wound = a;
                woundUntil = now() + 40;
                feedback.line(p.getEyePosition(), feedback.first());
            }
            interrupt(a, 4);
        }
        nourish();
        return feedback.first() == null ? end : feedback.first();
    }

    @Override boolean secondary() {
        var aim = targets.focus(16);
        goal = aim.point();
        if (hit(aim.actor(), 12)) {
            prey = aim.actor();
            sample = organ(prey);
            sampleUntil = now() + 100;
            feedback.line(p.getEyePosition(), goal.add(0, .9, 0));
        }
        return true;
    }

    @Override boolean primary() {
        Vec3 origin = p.position();
        boolean hunting = clock.hunting(now());
        String trait = now() < sampleUntil ? sample : "";
        int reach = hunting || trait.equals("wing") ? 16 : 10;
        var actor = targets.focus(reach).actor();
        if (trait.equals("wing") && can(prey) && p.distanceToSqr(prey) <= reach * reach
                && targets.seen(prey, p.getEyePosition(), reach)) actor = prey;
        Vec3 end;
        if (actor != null) {
            Vec3 delta = actor.position().subtract(origin);
            end = origin.add(delta.normalize().scale(Math.max(0, delta.length() - 1.4)));
        } else end = CastTravel.sweep(p, p, origin.add(p.getLookAngle().scale(reach)));
        Vec3 at = CastTravel.trail(p, end, reach);
        if (at == null && actor == null || at != null && !CastTravel.place(p, p, at)) return false;
        goal = at == null ? origin : at;
        feedback.heavy = true;
        boolean shell = hunting || trait.equals("shell");
        var victims = new LinkedHashSet<>(targets.nearby(goal, shell ? 4 : 3));
        targets.cut(origin.add(0, .8, 0), goal.add(0, .8, 0), 1.55, victims);
        for (var a : victims) {
            boolean execute = mobile(a) && a.getHealth() <= .3f * a.getMaxHealth();
            boolean tear = a == wound && now() < woundUntil;
            boolean sampled = !trait.isEmpty() && a == prey;
            if (!hit(a, (execute ? 48 : hunting ? 32 : 24) + (tear || sampled ? 10 : 0))) continue;
            if (shell) shove(a, goal, .86, .36);
            if ((hunting || trait.equals("jaw")) && a == actor) hit(a, 8, null);
            if (sampled) prey = null;
            feedback.line(origin.add(0, 1.3, 0), a.getBoundingBox().getCenter());
            if (tear) {
                wound = null;
                woundUntil = 0;
                nourish();
            }
            if (!a.isAlive() || a.getHealth() <= 0) clock.refundSkill();
            else interrupt(a, 12);
        }
        nourish();
        return true;
    }

    @Override void update(int age) {
        if (now() >= sampleUntil) { sample = ""; prey = null; }
        if (now() >= woundUntil) wound = null;
    }

    @Override void prepare() { goal = p.position(); }

    @Override void settle() {
        clock.frenzy(now());
        p.heal(6);
        goal = p.position();
        for (var a : targets.nearby(goal, 6)) hit(a, 24);
    }
}

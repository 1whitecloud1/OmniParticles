package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Composes the 15 cast handlers with scheduling, geometry, and status ownership. */
final class ReactionEffects {
    private ReactionEffects() {}

    static int perform(ReactionEffect e, ElementCombat.World state, boolean emit, ElectricConduct.Plan electric,
                       java.util.function.Predicate<LivingEntity> movement) {
        var timeline = state.timeline;
        int bonus = 0;
        switch (e.reaction()) {
            case FLASH_BOIL -> {
                for (var a : e.enemies(e.at(),e.radius())) {
                    e.hit(a,4f);
                    a.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,60),e.owner());
                    if (a instanceof Mob mob) mob.setTarget(null);
                }
            }
            case OVERLOAD_ARC -> {
                for (var a : e.enemies(e.at(),e.radius())) {
                    e.hit(a,4.5f);
                    if (movement.test(a)) e.outward(a,e.at(),1.15 * e.strength(),.55 * e.strength());
                    a.setSecondsOnFire(3);
                }
            }
            case PISTON_BURST -> {
                e.hit(e.target(),3);
                if (movement.test(e.target())) {
                    e.impulse(e.target(),e.aim().scale(1.35).add(0,.42,0));
                    timeline.launchCollision(e);
                }
                com.whitecloud233.modid.omniparticles.combat.CombatHooks.refundPrimary(e.owner(),20);
            }
            case PYRO_SPORE -> {
                e.hit(e.target(),1.5f);
                e.target().setSecondsOnFire(2);
                timeline.after(e,8, cast -> {
                    for (Vec3 center : new Vec3[]{cast.at(),cast.target().position()}) {
                        for (var a : cast.enemies(center,cast.radius())) {
                            cast.hit(a,2.5f); a.setSecondsOnFire(2);
                        }
                        ReactionPresentation.particles(cast,ParticleTypes.FLAME,center.add(0,.6,0),33,.9);
                    }
                });
            }
            case THERMAL_SHATTER -> {
                e.hit(e.target(),5f);
                for (var a : e.enemies(e.at(),e.radius())) if (a != e.target()) {
                    e.hit(a,2f); a.setSecondsOnFire(2);
                }
            }
            case ELECTRO_CONDUCT -> ElectricConduct.perform(e,state,electric);
            case HYDRO_HAMMER -> {
                // Beam follows the cast's horizontal aim, not the target's movement or the camera after cast.
                Vec3 end = e.at().add(e.aim().scale(e.radius()));
                double width = 1.5 * e.reach();
                for (var a : e.enemies(e.at(),e.radius() + width)) {
                    Vec3 delta = a.position().subtract(e.at());
                    double depth = delta.dot(e.aim());
                    double distance = Math.abs(delta.x * e.aim().z - delta.z * e.aim().x);
                    if (depth >= -.15 && depth <= e.radius() && Math.abs(delta.y) <= width && distance <= width) {
                        e.hit(a,3f);
                        if (movement.test(a)) e.impulse(a,end.subtract(a.position()).normalize().scale(1.15).add(0,.2,0));
                        a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,1));
                    }
                }
            }
            case VERDANT_BLOOM -> state.fields.fruit(e);
            case QUICKSAND_FREEZE -> {
                ReactionStatus.lock(e,timeline,40,() -> true);
                state.fields.mire(e);
            }
            case RAILGUN_BOOST -> {
                Vec3 start = e.target().position();
                Vec3 end = e.endClear(e.target(),e.aim().scale(e.radius()));
                e.hit(e.target(),3.5f);
                Vec3 track = end.subtract(start);
                double distance = track.length();
                if (distance > .1) {
                    for (var a : e.enemies(start,distance+1)) if (a != e.target() && along(a.position(),start,end,1)) e.hit(a,3f);
                    if (e.enemy(e.target()) && movement.test(e.target())) e.target().teleportTo(end.x,end.y,end.z);
                }
                e.owner().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,60,2));
                com.whitecloud233.modid.omniparticles.combat.CombatHooks.refundPrimary(e.owner(),60);
            }
            case CATALYZE_SURGE -> {
                state.status.expose(e);
                InfusionActions.addCharge(e.owner(),1f);
                com.whitecloud233.modid.omniparticles.variants.VariantHooks.emit(e.owner(),"regrowth_credit",e.at(),e.aim(),e.target(),40);
                if (com.whitecloud233.modid.omniparticles.form.MorphSessions.current(e.owner()).form().equals("shell"))
                    com.whitecloud233.modid.omniparticles.combat.CombatHooks.refundPrimary(e.owner(),40);
            }
            case PIEZOELECTRIC -> {
                resonate(e);
                timeline.after(e,16,ReactionEffects::resonate);
                timeline.after(e,32,ReactionEffects::resonate);
            }
            case SPORE_SCATTER -> {
                for (var a : e.enemies(e.at(),e.radius())) {
                    e.hit(a,1.5f);
                    if (a != e.target() && a.isAlive()) state.ledger(a).spread(e.level().getGameTime()*3,e.owner().getUUID(),Element.LANTERN);
                }
                for (var ally : ReactionFields.friends(e,e.at(),e.radius())) {
                    ally.heal(2f); state.status.cushion(ally);
                }
            }
            case CRYSTAL_SHATTER -> {
                e.hit(e.target(),5.5f);
                for (var a : e.enemies(e.at(),e.radius()))
                    if (a != e.target() && a.position().subtract(e.at()).normalize().dot(e.aim()) >= .5) e.hit(a,2.5f);
                bonus = 50;
            }
            case GILDED_COCOON -> state.status.cocoon(e,timeline);
        }
        if (emit) ReactionPresentation.cue(e);
        return bonus;
    }

    private static boolean along(Vec3 p, Vec3 a, Vec3 b, double radius) {
        Vec3 line = b.subtract(a);
        if (line.lengthSqr() < 1e-6) return false;
        double t = p.subtract(a).dot(line) / line.lengthSqr();
        return t >= 0 && t <= 1 && p.distanceToSqr(a.add(line.scale(t))) <= radius * radius;
    }

    private static void resonate(ReactionEffect e) {
        for (var a : e.enemies(e.target().position(),e.radius())) {
            e.hit(a,1.8f); ReactionStatus.stun(a);
        }
        ReactionPresentation.particles(e,ParticleTypes.ENCHANT,e.target().position().add(0,1,0),25,.85);
    }
}

package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementCombat;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Terminal outcomes are separate from the field tick, including whether a return was manual. */
final class GravityBursts {
    private long nextWave;
    private static void grant(LivingEntity actor, net.minecraft.core.Holder<MobEffect> effect, int ticks, int power) {
        actor.addEffect(new MobEffectInstance(effect,ticks,power));
    }
    void wave(ServerPlayer p, CombatTuning cast) {
        Vec3 at=p.position();
        float factor=cast.strength();
        double radius=cast.radius(5+.75*cast.stage());
        if (cast.is(Element.WATER) || cast.is(Element.STORM)) radius+=cast.radius(1+(cast.is(Element.WATER)?.1*cast.stage():0))*factor;
        int count=0;
        for (var actor:CombatWorld.enemies(p,at,radius)) {
            if (cast.is(Element.LANTERN) && actor instanceof Mob m && m.getTarget()==null) continue;
            count++;
            Vec3 speed=actor.getDeltaMovement().multiply(1,0,1);
            double up=.85;
            if (cast.is(Element.STEAM)) {
                up+=.75*factor;
                grant(actor,MobEffects.BLINDNESS,cast.duration(90),0);
                if (actor instanceof Mob m) m.setTarget(null);
            } else if (cast.is(Element.PULSE)) up+=.35*factor;
            else if (cast.is(Element.STORM)) {
                grant(actor,MobEffects.MOVEMENT_SLOWDOWN,cast.duration(18),6);
                CombatWorld.coated(p,actor,"gravity_wave",2*factor,at,false,true,cast);
            } else if (cast.is(Element.WATER)) {
                speed=SpecialMotion.flat(actor.position().subtract(at)).scale(1.35*factor);
                up=.65; actor.clearFire(); grant(actor,MobEffects.MOVEMENT_SLOWDOWN,cast.duration(60),3);
            }
            SpecialMotion.velocity(actor,speed.add(0,up,0));
            grant(actor,MobEffects.LEVITATION,cast.is(Element.AMBER)?30:40,0);
            ElementCombat.afflict(p,actor,actor.position());
        }
        if (cast.is(Element.PULSE)) {
            var velocity=p.getDeltaMovement();
            SpecialMotion.velocity(p,velocity.multiply(1,0,1).add(0,Math.max(0,velocity.y)+.55*factor,0));
            p.fallDistance=0;
        } else if (cast.is(Element.LANTERN)) for (var ally:CombatAllies.near(p,at,radius)) {
            ally.heal(2*factor); grant(ally,MobEffects.MOVEMENT_SPEED,cast.duration(60),2);
        }
        if (count>0 && SpecialMotion.now(p)>=nextWave) {
            nextWave=SpecialMotion.now(p)+60;
            ElementSurplus.creditCombat(p,Math.min(80,count*20),false);
        }
        SingularityVisual.wave(p,at,radius,cast);
        CombatFx.sound(p,at,SoundEvents.ENDERMAN_TELEPORT,.6f,1.8f);
    }
    double nova(ServerPlayer p, Vec3 at, double radius, CombatTuning cast, int enemies) {
        float factor=cast.strength();
        int count=Math.min(8,enemies), paid=0;
        double force=1.4;
        if (cast.is(Element.PULSE)) {
            radius+=cast.radius(cast.overdrive()?3.5:2)*factor;
            force+=(cast.overdrive()?2:1.4)*factor;
        } else if (cast.is(Element.STORM)) force-=.4*factor;
        for (var actor:CombatWorld.enemies(p,at,radius)) {
            if (!CombatWorld.coated(p,actor,"singularity_nova",7+1.5f*count,at,false,false,cast)) continue;
            paid++;
            if (cast.is(Element.WATER)) {
                actor.clearFire();
                CombatWorld.coated(p,actor,"tidal_slam",factor,at,false,true,cast);
                SpecialMotion.velocity(actor,at.subtract(actor.position()).normalize().scale(1.1));
            } else CombatWorld.push(actor,at,force,.25);
            if (cast.is(Element.STEAM)) actor.igniteForSeconds(Math.max(1,Math.round(3*factor)));
            if (cast.is(Element.STORM)) grant(actor,MobEffects.MOVEMENT_SLOWDOWN,cast.duration(25),6);
            if (cast.is(Element.AMBER)) grant(actor,MobEffects.MOVEMENT_SLOWDOWN,cast.duration(cast.overdrive()?120:90),5);
        }
        if (cast.is(Element.LANTERN)) for (var ally:CombatAllies.near(p,at,radius)) ally.heal((2+.6f*count)*factor);
        if (paid>0) ElementSurplus.creditCombat(p,Math.min(150,25*paid),false);
        return radius;
    }
    void absorb(ServerPlayer p, CombatTuning cast, int enemies, int threats, int samples, boolean manual, boolean mature) {
        if (manual) grant(p,MobEffects.DAMAGE_RESISTANCE,27,0);
        if (cast.is(Element.STEAM)) grant(p,MobEffects.FIRE_RESISTANCE,cast.duration(90),0);
        if (cast.is(Element.STORM)) grant(p,MobEffects.MOVEMENT_SPEED,cast.duration(60),2);
        if (cast.is(Element.PULSE) && manual) {
            if (mature && enemies+threats>0) CombatHooks.refundPrimary(p,cast.duration(90));
            grant(p,MobEffects.JUMP,cast.duration(45),2);grant(p,MobEffects.MOVEMENT_SPEED,cast.duration(45),0);
        }
        if (cast.is(Element.LANTERN)) for (var ally:CombatAllies.near(p,p.position(),cast.radius(8)*cast.strength())) {
            ally.heal((2.5f+.5f*Math.min(6,enemies+samples+threats))*cast.strength());
            grant(ally,MobEffects.REGENERATION,cast.duration(90),1);
        }
        if (cast.is(Element.WATER)) {
            p.clearFire();p.removeEffect(MobEffects.POISON);p.removeEffect(MobEffects.WITHER);
            grant(p,MobEffects.WATER_BREATHING,cast.duration(120),0);
            grant(p,MobEffects.MOVEMENT_SPEED,cast.duration(120),0);
            grant(p,MobEffects.DAMAGE_RESISTANCE,27,0);
        }
        if (cast.is(Element.AMBER)) {
            grant(p,MobEffects.DAMAGE_RESISTANCE,cast.duration(cast.overdrive()?120:90),1);
            if (mature) ElementSurplus.creditCombat(p,Math.round(40*Math.min(3,enemies)*cast.strength()),false);
        }
        if (mature) {
            ElementSurplus.creditCombat(p,(manual?65:35)*Math.min(6,enemies)+20*Math.min(6,threats),false);
            ElementSurplus.creditAmbient(p,20*Math.min(5,samples));
        }
    }
}

package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.ElementSurplus;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Secondary effects are settled only after a native shatter has actually removed health or absorption. */
final class ShatterEffects {
    private ShatterEffects() {}
    static int landed(ServerPlayer p, LivingEntity target, Vec3 origin, Vec3 aim, CombatTuning cast,
                      int stacks, boolean enemy, boolean heated, boolean wet) {
        int refund=0;
        boolean killed=!target.isAlive();
        float factor=cast.strength();
        if (cast.is(Element.STEAM)) {
            if (enemy && (heated || killed)) ElementSurplus.creditCombat(p,Math.round(60*factor),false);
            if (heated || killed) for (var other:CombatWorld.enemies(p,origin,cast.radius(5)*factor)) {
                other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,cast.duration(60),0),p);
            }
            if (!killed) target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,cast.duration(60),0),p);
        } else if (cast.is(Element.STORM)) {
            int left=3;
            for (var other:CombatWorld.enemies(p,origin,cast.radius(6))) {
                if (other!=target && CombatWorld.coated(p,other,"decon_arc",2*factor,origin,false,true,cast)) {
                    OrganShaderFx.beam(p,origin,other.position(),OrganShaderFx.LIGHTNING,1,cast);
                    other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(10),6),p);
                    if (--left==0) break;
                }
            }
            if (killed) refund=cast.duration(60);
        } else if (cast.is(Element.PULSE)) {
            var seen=new HashSet<UUID>();
            seen.add(target.getUUID());
            Vec3 start=origin;
            if (stacks>=4) {
                start=bounce(p,origin,cast,seen);
                refund=cast.duration(30);
            }
            if (killed) bounce(p,start,cast,seen);
        } else if (cast.is(Element.LANTERN)) {
            double radius=cast.radius(7)*factor;
            for (var ally:CombatAllies.near(p,origin,radius)) {
                ally.heal((1.5f+.6f*stacks)*factor);
                ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,cast.duration(60)),p);
            }
        } else if (cast.is(Element.WATER)) {
            for (var other:CombatWorld.enemies(p,origin,cast.radius(4.5)*factor)) {
                other.clearFire();
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,cast.duration(60),3),p);
                CombatWorld.push(other,origin,.9*factor,.08);
            }
            if (killed && wet && enemy) ElementSurplus.creditCombat(p,Math.round(50*factor),false);
        } else if (cast.is(Element.AMBER)) {
            for (var other:CombatWorld.enemies(p,origin,cast.radius(cast.overdrive()?6.5:5)*factor)) {
                if (other!=target && other.position().subtract(origin).normalize().dot(aim)>=.45)
                    CombatWorld.coated(p,other,"decon_crystal",(2.5f+.6f*stacks)*factor,origin,false,true,cast);
            }
        }
        if (killed) {
            for (var other:CombatWorld.enemies(p,origin,cast.radius(3.5))) {
                if (other!=target && CombatWorld.coated(p,other,"decon_splinter",4,origin,false,false,cast))
                    CombatWorld.push(other,origin,.5,.08);
            }
            if (enemy) ElementSurplus.creditCombat(p,220,true);
        }
        return refund;
    }
    private static Vec3 bounce(ServerPlayer p, Vec3 origin, CombatTuning cast, Set<UUID> seen) {
        for (var actor:CombatWorld.enemies(p,origin,cast.radius(4.5)*cast.strength())) {
            if (!seen.add(actor.getUUID())) continue;
            CombatWorld.coated(p,actor,"decon_ricochet",4*cast.strength(),origin,false,true,cast);
            return actor.position();
        }
        return origin;
    }
}

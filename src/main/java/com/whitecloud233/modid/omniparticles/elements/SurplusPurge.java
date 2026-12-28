package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Consumes surplus once before dispatch; never spends the action/particle pool. */
final class SurplusPurge {
    private SurplusPurge() {}
    static void cast(ServerPlayer player) {
        if (MorphSessions.current(player).nativeBody() || ElementSurplus.stage(player) < 4) {
            InfusionActions.notice(player,"element.omniparticles.purge.stage"); return;
        }
        Element coat = ElementLoadout.equipped(player).orElse(null);
        float factor = ElementLoadout.strength(player);
        Vec3 pos = player.position();
        float visualHeight=player.getBbHeight();
        int paid = ElementSurplus.drainForPurge(player);
        if (paid == 0) return;
        float fraction = paid/(float)Surplus.CAPACITY;
        double radius=12+4*fraction;
        float damage=8+10*fraction;
        var cast=ReactionEffect.capture(player,player,pos,Reaction.OVERLOAD_ARC,1f,1f);
        List<LivingEntity> victims=cast.enemies(pos,radius).stream().sorted(Comparator.comparingDouble(LivingEntity::getHealth).reversed()).limit(64).toList();
        for (int i=0;i<victims.size();i++) {
            var actor=victims.get(i);
            if (!cast.hit(actor,damage)) continue;
            cast.outward(actor,pos,2.2+(coat==Element.PULSE ? 1.2*factor : 0),.45);
            if (coat==Element.STEAM) {
                actor.setSecondsOnFire(Math.max(1,(int)(4*factor)));
                actor.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,Math.round(80*factor)));
                actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,Math.round(80*factor),2));
            } else if (coat==Element.STORM) {
                ReactionStatus.stun(actor); if (i<3 && actor.isAlive()) cast.hit(actor,6*factor);
            } else if (coat==Element.WATER || coat==Element.AMBER) {
                actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        Math.round((coat==Element.WATER?80:30)*factor),coat==Element.WATER?3:6));
            }
        }
        if (coat==Element.LANTERN) for (var ally:ReactionFields.friends(cast,pos,radius)) {
            ally.heal(6*factor);
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION,Math.round(100*factor),2));
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,Math.round(100*factor),2));
        }
        if (coat==Element.AMBER) player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,Math.round(80*factor),2));
        if (coat==Element.WATER) {
            player.clearFire();
            for (var effect : List.copyOf(player.getActiveEffects())) if (!effect.getEffect().isBeneficial()) player.removeEffect(effect.getEffect());
        }
        SurfaceAlchemy.interact(player,"purge",pos);
        VariantHooks.emit(player,"purge");
        var level = player.serverLevel();
        if(!SurplusVisuals.purge(player,pos,radius,visualHeight)) for (int i=0;i<24;i++) {
            double angle=i*Math.PI/12;
            for (double ratio : new double[]{.45,.75,1}) {
                Vec3 point=pos.add(Math.cos(angle)*radius*ratio,.15,Math.sin(angle)*radius*ratio);
                ReactionPresentation.particles(cast,ParticleTypes.END_ROD,point,4,.35);
            }
        }
        level.playSound(null,pos.x,pos.y,pos.z,SoundEvents.GENERIC_EXPLODE,SoundSource.PLAYERS,1.4f,.73f);
        if (Boolean.getBoolean("omniparticles.nativeQa"))
            org.slf4j.LoggerFactory.getLogger("OmniNativeQA").info("OMNI_P5_PURGE paid={} radius={} damage={} coat={}",paid,radius,damage,coat);
    }
}

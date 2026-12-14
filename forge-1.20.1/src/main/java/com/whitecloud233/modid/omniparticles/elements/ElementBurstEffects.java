package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import com.whitecloud233.modid.omniparticles.variants.VariantHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class ElementBurstEffects {
    private ElementBurstEffects() {}

    static void cast(ServerPlayer player, Element element, boolean preset, float charge) {
        var world = player.serverLevel();
        var pos = player.position();
        float radius = preset ? 4f : 2.4f;
        var cast = ReactionEffect.capture(player,player,pos,Reaction.FLASH_BOIL,1f,1f);
        int hits = 0;
        if (preset && element == Element.WATER) {
            hits = jet(cast);
        } else if (preset && element == Element.PULSE) {
            for (var ally : ReactionFields.friends(cast,pos,4))
                if (ally.fallDistance>1) ally.fallDistance=0;
            ReactionPresentation.particles(cast,ParticleTypes.HAPPY_VILLAGER,pos.add(0,.6,0),28,.85);
        } else if (preset && element == Element.LANTERN) {
            ReactionPresentation.particles(cast,ParticleTypes.GLOW,pos.add(0,.85,0),45,1.25);
        } else {
            for (var target : cast.enemies(pos,radius)) {
                float before = target.getHealth()+target.getAbsorptionAmount();
                if (cast.hit(target,3f+charge)) {
                    CombatHit.report(player,target,"mixture",before-target.getHealth()-target.getAbsorptionAmount(),target.position());
                    hits++;
                }
                if (preset && element == Element.STORM) ReactionStatus.stun(target);
                if (preset && element == Element.STEAM) {
                    target.setSecondsOnFire(2);
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,20));
                }
            }
        }
        if (hits>0) ElementSurplus.creditCombat(player,Math.min(140,35*hits),false);
        SurfaceAlchemy.interact(player,"burst",pos);
        VariantHooks.emit(player,"burst");
        world.playSound(null,pos.x,pos.y,pos.z,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.65f,.85f);
        world.sendParticles(ParticleTypes.ENCHANT,pos.x,pos.y+.5,pos.z,27,radius/3,.32,radius/3,.3);
    }

    private static int jet(ReactionEffect e) {
        var player = e.owner();
        var world = e.level();
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle(), end = eye;
        for (int step=1;step<=40;step++) {
            var p = eye.add(look.scale(step*.25));
            if (!world.hasChunkAt(BlockPos.containing(p))) break;
            end = p;
        }
        var blockHit = world.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        if (blockHit.getType()==HitResult.Type.BLOCK) end = blockHit.getLocation();
        double reach=end.distanceTo(eye);
        for (double d=0;d<reach;d+=.4)
            ReactionPresentation.particles(e,ParticleTypes.SPLASH,eye.add(look.scale(d)),3,.13);
        int hits=0;
        for (var target : e.enemies(eye,reach+1)) {
            Vec3 center=target.getBoundingBox().getCenter(), offset=center.subtract(eye);
            double depth=offset.dot(look);
            if (depth<0 || depth>reach || offset.subtract(look.scale(depth)).lengthSqr()>.94*.94) continue;
            if (world.clip(new ClipContext(eye,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getType()==HitResult.Type.BLOCK) continue;
            target.clearFire();
            float before=target.getHealth()+target.getAbsorptionAmount();
            if (e.hit(target,4)) {
                CombatHit.report(player,target,"water_jet",before-target.getHealth()-target.getAbsorptionAmount(),target.position());
                hits++;
                VariantHooks.emit(player,"jet_hit",target.position(),look,target,0);
            }
        }
        if (blockHit.getType()==HitResult.Type.BLOCK) VariantHooks.emit(player,"jet_wall",end,look,null,0);
        player.clearFire();
        return hits;
    }

    static void rebound(ServerPlayer p, double impulse) {
        VariantHooks.emit(p,"rebound");
        p.serverLevel().sendParticles(ParticleTypes.POOF,p.getX(),p.getY()+.05,p.getZ(),18,.5,.13,.5,.09);
    }
}

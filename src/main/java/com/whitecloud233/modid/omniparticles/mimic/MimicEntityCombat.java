package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.CombatHit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

final class MimicEntityCombat {
    static final Set<String> ATTACKS = Set.of("uppercut","cleave","roar","menace","ram","fuse","fake_fuse","laser",
        "sonic","fang_bite","illusions","fatigue","scatter","ink","glow_ink","sting","regen_sting","tongue",
        "call_silverfish","strike","cloud_effect","magnet");
    private MimicEntityCombat() {}

    static boolean allowed(ServerPlayer p, LivingEntity target) {
        return com.whitecloud233.modid.omniparticles.combat.CombatRelations.eligible(p,target,true);
    }

    static LivingEntity target(ServerPlayer p, int range) {
        Entity entity = MimicSampling.target(p, range, false, other -> other instanceof LivingEntity living && allowed(p,living));
        return entity instanceof LivingEntity living ? living : null;
    }

    static boolean hit(ServerPlayer p, LivingEntity target, String action, float damage, double impulse, DamageSource source) {
        if ((!allowed(p,target) && !friendlyBurst(p,target,action)) || !p.hasLineOfSight(target)) return false;
        float prior = target.getHealth()+target.getAbsorptionAmount();
        damage *= com.whitecloud233.modid.omniparticles.tuning.Tuning.number(p,"damage");
        if (!(damage > 0) || !Float.isFinite(damage) || !target.hurt(source,damage)) return false;
        float actual = prior-target.getHealth()-target.getAbsorptionAmount();
        if (actual <= 0) return false;
        if (impulse > 0) target.knockback(impulse,p.getX()-target.getX(),p.getZ()-target.getZ());
        CombatHit.report(p,target,"mimic/"+action,actual,target.position());
        p.serverLevel().sendParticles(ParticleTypes.CRIT,target.getX(),target.getY()+target.getBbHeight()*.5,target.getZ(),8,.18,.22,.18,.08);
        return true;
    }

    static boolean perform(ServerPlayer p, CompoundTag form, String action) {
        String id = MimicAppearance.species(form);
        int reach = switch (action) {
            case "laser","sonic" -> 18;
            case "tongue" -> 5;
            default -> Math.max(3,(int)Math.ceil(p.getBbWidth()+1.5));
        };
        return switch (action) {
            case "uppercut","cleave","fang_bite","tongue","sting","laser","sonic" -> {
                var target = target(p,reach);
                if (target == null || action.equals("laser") && (!p.isInWater() || !target.isInWater())) yield false;
                int damage = switch (action) {
                    case "tongue" -> 4; case "sting" -> 5; case "laser" -> 8; case "sonic" -> 16;
                    default -> switch (id) { case "warden" -> 30; case "iron_golem","piglin_brute" -> 16; default -> 8; };
                };
                if (action.equals("cleave") && p.getMainHandItem().getItem() instanceof AxeItem) damage+=2;
                if (action.equals("sting") && MimicMemory.traits(p).getBoolean("BeeStung")) yield false;
                var source = action.equals("sonic") ? p.damageSources().sonicBoom(p) : p.damageSources().playerAttack(p);
                boolean done = hit(p,target,action,damage,action.equals("uppercut")?1.12:.51,source);
                if (done && action.equals("sonic")) {
                    line(p,target.position().add(0,target.getBbHeight()*.45,0),true);
                    p.playSound(SoundEvents.WARDEN_SONIC_BOOM,1,1);
                }
                if (done && action.equals("laser")) line(p,target.position().add(0,target.getBbHeight()*.45,0),false);
                if (done && action.equals("sting")) {
                    target.addEffect(new MobEffectInstance(MobEffects.POISON,120,0),p);
                    MimicMemory.traits(p).putBoolean("BeeStung",true);
                }
                yield done;
            }
            case "ram" -> {
                Vec3 look = p.getLookAngle();
                var target = target(p,4);
                if (target != null) hit(p,target,action,8,1.25,p.damageSources().playerAttack(p));
                yield MimicMobility.launch(p,new Vec3(look.x,0,look.z).normalize().scale(1.4).add(0,.24,0));
            }
            case "roar" -> {
                p.playSound(SoundEvents.RAVAGER_ROAR,1.2F,1);
                burst(p,action,4,6,.85);
                yield true;
            }
            case "menace" -> {
                p.playSound(SoundEvents.PILLAGER_AMBIENT,1.2F,.65F);
                status(p,4,MobEffects.MOVEMENT_SLOWDOWN,60);
                yield true;
            }
            case "fuse" -> {
                var cost = MimicItems.find(p,Items.GUNPOWDER);
                if (!com.whitecloud233.modid.omniparticles.settings.RoomRules.party(p)) {if (cost == null) yield false;cost.consume(p);}
                float radius = form.getBoolean("Charged") ? 8 : 4;
                burst(p,action,radius,radius*3,.85);
                yield true;
            }
            case "fake_fuse" -> {
                p.playSound(SoundEvents.CREEPER_PRIMED,.9F,1);
                p.serverLevel().sendParticles(ParticleTypes.SMOKE,p.getX(),p.getY()+.45,p.getZ(),12,.3,.4,.3,.01);
                yield true;
            }
            case "ink","glow_ink" -> {
                p.serverLevel().sendParticles(action.equals("glow_ink") ? ParticleTypes.GLOW_SQUID_INK : ParticleTypes.SQUID_INK,
                    p.getX(),p.getY()+.35,p.getZ(),32,.65,.32,.65,.1);
                status(p,3.5,MobEffects.BLINDNESS,60);
                yield true;
            }
            case "scatter" -> MimicMobility.launch(p,p.getLookAngle().scale(-.8).add(0,.18,0));
            case "fatigue" -> {
                p.playSound(SoundEvents.ELDER_GUARDIAN_CURSE,1,1);
                status(p,10,MobEffects.DIG_SLOWDOWN,200);
                yield true;
            }
            case "call_silverfish" -> {
                var target = target(p,12);
                if (target == null) yield false;
                boolean acted = false;
                for (var mob : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Silverfish.class,
                        p.getBoundingBox().inflate(10), q -> q.isAlive() && q.hasLineOfSight(target)).stream().limit(6).toList()) {
                    mob.setTarget(target);
                    acted = true;
                }
                yield acted;
            }
            case "regen_sting" -> {
                var cost = MimicItems.find(p,Items.HONEY_BOTTLE);
                if (cost == null || !MimicMemory.traits(p).getBoolean("BeeStung")) yield false;
                cost.consume(p);
                MimicMemory.traits(p).putBoolean("BeeStung",false);
                yield true;
            }
            case "illusions" -> {
                var level = p.serverLevel();
                level.sendParticles(ParticleTypes.WITCH,p.getX(),p.getY()+.9,p.getZ(),80,1.7,.6,1.7,.025);
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,80,0,false,false));
                yield true;
            }
            case "strike" -> {
                var aimed = MimicSampling.aimedBlock(p);
                if (aimed == null) yield false;
                var lightning = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
                if (lightning == null) yield false;
                lightning.moveTo(aimed.getLocation()); lightning.setVisualOnly(true);
                if (!p.serverLevel().addFreshEntity(lightning)) yield false;
                for (var q : p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                        new net.minecraft.world.phys.AABB(aimed.getBlockPos()).inflate(2), t -> allowed(p,t)))
                    hit(p,q,action,8,.3,p.damageSources().playerAttack(p));
                yield true;
            }
            case "magnet" -> {
                for (var orb : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,
                        p.getBoundingBox().inflate(6)).stream().limit(24).toList())
                    orb.setDeltaMovement(p.position().subtract(orb.position()).normalize().scale(.65));
                yield true;
            }
            case "cloud_effect" -> {
                status(p,3,MobEffects.POISON,60);
                p.serverLevel().sendParticles(ParticleTypes.ENTITY_EFFECT,p.getX(),p.getY()+.2,p.getZ(),44,1.5,.3,1.5,.03);
                yield true;
            }
            default -> false;
        };
    }

    private static boolean friendlyBurst(ServerPlayer p,LivingEntity target,String action){
        return (action.equals("roar")||action.equals("fuse")||action.equals("tnt"))&&com.whitecloud233.modid.omniparticles.settings.RoomRules.friendlyArea(p,target);
    }
    static void burst(ServerPlayer p, String action, float radius, float amount, double force) {
        var level = p.serverLevel();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,p.getX(),p.getY()+.3,p.getZ(),1,0,0,0,0);
        level.playSound(null,p.blockPosition(),SoundEvents.GENERIC_EXPLODE,net.minecraft.sounds.SoundSource.PLAYERS,1,1);
        for(var t : level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
                e -> (allowed(p,e)||friendlyBurst(p,e,action)) && e.distanceToSqr(p) < radius*radius).stream().limit(30).toList())
            hit(p,t,action,amount,force,p.damageSources().explosion(p,p));
    }

    private static void status(ServerPlayer p, double radius, net.minecraft.world.effect.MobEffect effect, int duration) {
        for (var q : p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
                t-> allowed(p,t) && t.distanceToSqr(p)<radius*radius && p.hasLineOfSight(t)).stream().limit(30).toList())
            q.addEffect(new MobEffectInstance(effect,duration),p);
    }

    private static void line(ServerPlayer p, Vec3 end, boolean sonic) {
        var start = p.getEyePosition();
        var gap = end.subtract(start);
        for (int i=0;i<=15;i++) {
            var pos = start.add(gap.scale(i/15D));
            p.serverLevel().sendParticles(sonic ? ParticleTypes.SONIC_BOOM : ParticleTypes.BUBBLE,
                pos.x,pos.y,pos.z,1,0,0,0,0);
        }
    }
}

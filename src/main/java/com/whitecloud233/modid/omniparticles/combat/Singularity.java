package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Flight, opening, pull cadence and the one terminal resolution own a single 240-cell loan. */
final class Singularity {
    static final String LEASE = "combat:singularity";
    private static final double RADIUS=6, WAVE_RADIUS=5;
    private final Set<UUID> caught = new HashSet<>();
    private final SingularityVisual visual=new SingularityVisual();
    private Vec3 center, direction;
    private double distance;
    private long opened = -1;
    private int serial;
    private CombatTuning castCoat; // A core keeps the element it was thrown with (Bedrock Singularity.mod).
    private CombatTuning liveCoat(ServerPlayer p) {
        var now=CombatTuning.now(p);
        return castCoat==null?now:new CombatTuning(castCoat.element(),castCoat.strength(),now.stage());
    }

    boolean active() { return center != null; }
    boolean pulling(){return active()&&opened>=0;}
    int serial() { return serial; }

    Vec3 aimed(ServerPlayer player) {
        if (center==null || opened<0) return null;
        Vec3 delta=center.subtract(player.getEyePosition());
        return delta.lengthSqr()<=64 && delta.normalize().dot(player.getLookAngle())>.94
                && CombatWorld.clear(player,player.getEyePosition(),center) ? center : null;
    }

    void cast(ServerPlayer owner, CombatCooldowns cooldowns) {
        if (active() || !cooldowns.ready(owner, "singularity_cast")) return;
        if (!MorphResources.borrow(owner, LEASE, 240)) {
            CombatCooldowns.notice(owner, "本体可用微粒不足");
            return;
        }
        cooldowns.start(owner, "singularity_cast", 6);
        center = owner.getEyePosition();
        direction = owner.getLookAngle();
        distance = 0;
        opened = -1;
        serial++;
        castCoat=CombatTuning.now(owner);
        visual.begin();
        visual.track(owner,center,direction,false,RADIUS,castCoat);
        CombatFx.sound(owner, center, SoundEvents.ENDERMAN_TELEPORT, .7f, .6f);
    }

    void tick(ServerPlayer owner, long now) {
        if (center == null) return;
        if (opened < 0) {
            Vec3 end = center.add(direction.scale(Math.min(1.5, 10 - distance)));
            var hit = CombatWorld.sweep(owner, center, end, .12, false, Set.of());
            if (hit.unloaded()) {
                clear(owner);
                return;
            }
            distance += center.distanceTo(hit.point());
            center = hit.wall() == null ? hit.point() : hit.point().subtract(direction.scale(.02));
            var cast=liveCoat(owner);
            if(hit.target()!=null||hit.wall()!=null||distance>=9.999) {
                opened=now;
                sample(owner,0);
                visual.open(owner,center,RADIUS,cast);
            } else visual.track(owner,center,direction,false,RADIUS,cast);
            return;
        }
        long age = now - opened;
        if (age >= 70) {
            clear(owner);
            return;
        }
        if (age % 2 != 0) return;
        if(age%6==0)Assimilation.collect(owner,center,RADIUS);
        if(age%10==0)sample(owner,age/10);
        visual.track(owner,center,Vec3.ZERO,true,RADIUS,liveCoat(owner));
        for (var target : CombatWorld.enemies(owner, center, RADIUS)) {
            caught.add(target.getUUID());
            Vec3 delta = center.subtract(target.getBoundingBox().getCenter());
            target.setDeltaMovement(delta.normalize().scale(Math.min(.78, delta.length())));
            target.hurtMarked = true;
            if (age > 0 && age % 12 == 0) CombatWorld.gravityPulse(owner,target,center);
        }
        for (var item : owner.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(center, center).inflate(RADIUS))) {
            Vec3 d = center.subtract(item.position());
            if (d.lengthSqr() <= RADIUS*RADIUS && CombatWorld.clear(owner, center, item.position())) {
                item.setDeltaMovement(d.normalize().scale(Math.min(.78, d.length())));
                item.hurtMarked = true;
            }
        }
    }

    private void sample(ServerPlayer owner,long step) {
        double ring=step==0?0:Math.min(RADIUS*.65,1+step*.45), angle=step*2.3999632;
        var level=owner.serverLevel();
        BlockPos at=BlockPos.containing(center.add(Math.cos(angle)*ring,0,Math.sin(angle)*ring));
        if(!level.hasChunk(at.getX()>>4,at.getZ()>>4))return;
        for(int down=0;down<6;down++) {
            var block=level.getBlockState(at.below(down));
            if(!block.isAir()&&!block.liquid()) {
                visual.addInk(CannonMaterial.of(block).ink());
                break;
            }
        }
    }

    void finish(ServerPlayer owner, boolean absorb) {
        if (!active()) return;
        Vec3 at = center;
        float amount = 7 + 1.5f * Math.min(8, caught.size());
        var cast=liveCoat(owner);
        clear(owner);
        visual.terminal(owner,at,RADIUS,absorb,cast);
        if (absorb) {
            owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 27));
            CombatFx.sound(owner, at, SoundEvents.ENDERMAN_TELEPORT, .7f, 1.35f);
        } else {
            for (var target : CombatWorld.enemies(owner, at, RADIUS)) {
                if (CombatWorld.damage(owner, target, "singularity_nova", amount, at, false, false))
                    CombatWorld.push(target, at, 1.4, .25);
            }
            CombatFx.sound(owner, at, SoundEvents.GENERIC_EXPLODE, .75f, .65f);
        }
    }

    void wave(ServerPlayer owner) {
        var at = owner.position();
        for (var target : CombatWorld.enemies(owner, at, WAVE_RADIUS)) {
            target.setDeltaMovement(0, .65, 0);
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40));
        }
        SingularityVisual.wave(owner,at,WAVE_RADIUS,CombatTuning.now(owner));
        CombatFx.sound(owner, at, SoundEvents.ENDERMAN_TELEPORT, .6f, 1.8f);
    }

    void clear(ServerPlayer owner) {
        visual.stop(owner);
        center = null;
        castCoat = null;
        caught.clear();
        MorphResources.release(owner, LEASE);
    }
}

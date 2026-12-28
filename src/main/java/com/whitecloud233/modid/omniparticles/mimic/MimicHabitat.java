package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Environmental traits do not assign vanilla movement abilities or persistent global effects. */
final class MimicHabitat {
    private static final UUID HEALTH = UUID.fromString("725adaaf-5377-4e22-bb07-2ddf04e4b903");
    private static final UUID HEAVY = UUID.fromString("feb5e285-767a-4d11-8ccb-62367d2cd96d");
    private static final Map<ServerPlayer,Long> REVEALED = new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> NEXT_REACTION = new WeakHashMap<>();

    private MimicHabitat() {}
    static MimicDefinitions.Species active(ServerPlayer p) {
        return MimicAppearance.ENTITY.equals(MorphSessions.current(p).form())
            ? MimicDefinitions.species(MimicAppearance.species(MimicMemory.active(p))) : null;
    }

    static void body(ServerPlayer p, MimicDefinitions.Species species, boolean replay, boolean persisted) {
        MimicLaterTraits.body(p, species);
        var max=p.getAttribute(Attributes.MAX_HEALTH);
        var knock=p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        float before=p.getMaxHealth(), health=p.getHealth();
        var saved=MimicMemory.traits(p);
        float ratio=Math.min(1F,Math.max(0F,health/Math.max(1,before)));
        if(replay && saved.contains("BodyRatio") && Float.isFinite(saved.getFloat("BodyRatio")))
            ratio=Math.min(1F,Math.max(0F,saved.getFloat("BodyRatio")));
        if(species!=null)saved.putFloat("BodyRatio",ratio);
        else if(!persisted)saved.remove("BodyRatio");
        if (max!=null) {
            max.removeModifier(HEALTH);
            if (species!=null) max.addTransientModifier(new AttributeModifier(HEALTH,"Mimic species body",
                species.health()-20D,AttributeModifier.Operation.ADDITION));
            if (p.isAlive() && (replay || Math.abs(before-p.getMaxHealth())>.001))
                p.setHealth(Math.max(.05F,Math.min(p.getMaxHealth(),ratio*p.getMaxHealth())));
        }
        if (knock!=null) {
            knock.removeModifier(HEAVY);
            if (species!=null&&species.has("heavy")) knock.addTransientModifier(new AttributeModifier(HEAVY,
                "Mimic heavy body", .85,AttributeModifier.Operation.ADDITION));
        }
    }

    static void tick(ServerPlayer p) {
        var species=active(p);
        if (species==null || !p.isAlive()) return;
        var level=p.serverLevel();
        long now=level.getGameTime();
        MimicLaterTraits.tick(p, species, now);
        MimicMemory.traits(p).putFloat("BodyRatio",Math.min(1F,p.getHealth()/p.getMaxHealth()));
        if (species.has("fireproof") && p.isOnFire()) p.clearFire();
        if (species.has("glide") && !p.onGround() && p.getDeltaMovement().y < -.11 && p.isShiftKeyDown()) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(.99,0,.99).add(0,-.105,0));
            p.fallDistance=0;
        }
        if (species.has("float") && !p.onGround() && p.getDeltaMovement().y < -.085) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(1,0,1).add(0,-.045,0));
            p.hurtMarked=true;
            p.fallDistance=0;
        }
        if (species.has("wall_crawl") && p.horizontalCollision && p.isShiftKeyDown())
            p.setDeltaMovement(p.getDeltaMovement().multiply(1,0,1).add(0,.19,0));
        if (now%20!=0) return;
        boolean water=p.isInWater(), sun=level.isDay() && level.canSeeSky(p.blockPosition()) && !p.isInWaterOrRain();
        if (water && !species.has("nautilus_ride") && (species.has("swim") || species.has("waterbreath"))) {
            p.setAirSupply(p.getMaxAirSupply());
            if (species.has("swim") && !species.id().equals("turtle"))
                grant(p,MobEffects.CONDUIT_POWER,45,0);
        } else if (!water && species.has("waterbound")) p.hurt(p.damageSources().dryOut(),1);
        if (species.has("sunburn") && !p.isCreative() && sun && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty())
            p.setSecondsOnFire(3);
        if (species.has("water_hurts") && p.isInWaterOrRain()) {
            if (p.hurt(p.damageSources().drown(),2F) && species.id().equals("enderman"))
                MimicMobility.blink(p,MimicMemory.active(p),4,false);
        }
        if (species.has("nightvision")) grant(p,MobEffects.NIGHT_VISION,240,0);
        if (species.has("lava_walk")) grant(p,p.isInLava()?MobEffects.MOVEMENT_SPEED:MobEffects.MOVEMENT_SLOWDOWN,42,0);
        if (species.has("equine") && !water || species.has("darkrun") && !sun)
            grant(p,MobEffects.MOVEMENT_SPEED,42,species.has("equine")?1:0);
        if (species.has("dolphin_wake") && water)
            for (var other:level.getEntitiesOfClass(ServerPlayer.class,p.getBoundingBox().inflate(6),
                    q->q.isInWater()&&(q==p||com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(p,q))))
                grant(other,MobEffects.DOLPHINS_GRACE,45,0);
        if (species.has("fishheal") && (p.getMainHandItem().is(Items.COD)||p.getMainHandItem().is(Items.SALMON))) p.heal(1);
        if (species.has("luminous")) level.sendParticles(ParticleTypes.GLOW,p.getX(),p.getY()+p.getBbHeight()*.55,p.getZ(),4,.25,.15,.25,.01);
        if (species.has("collect")) collect(p,species);
    }

    static void grant(ServerPlayer p, net.minecraft.world.effect.MobEffect effect, int ticks, int level) {
        var old=p.getEffect(effect);
        if (old==null || old.getAmplifier()<=level && old.getDuration()<ticks)
            p.addEffect(new MobEffectInstance(effect,ticks,level,false,false,true));
    }

    private static void collect(ServerPlayer p,MimicDefinitions.Species species) {
        String filter=MimicMemory.traits(p).getString("AllayFilter");
        if ("allay".equals(species.id()) && filter.isEmpty()) return;
        int capacity="hopper_minecart".equals(species.id())?5:9;
        var storage=MimicStations.owned(p,"cargo/"+species.id(),capacity);
        for (var item:p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                p.getBoundingBox().inflate(3),e -> e.isAlive() && !e.hasPickUpDelay() && e.getOwner()==null && p.hasLineOfSight(e))) {
            var stack=item.getItem();
            if (!filter.isEmpty()&&!BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(filter)) continue;
            int before=stack.getCount();
            var remainder=storage.addItem(stack.copy());
            if (remainder.getCount()==before) continue;
            if (remainder.isEmpty()) item.discard(); else item.setItem(remainder);
            break;
        }
    }

    static boolean disguised(ServerPlayer p,Mob mob) {
        var s=active(p);
        if (s==null) return MimicAppearance.ENTITY.equals(MorphSessions.current(p).form())
            && MimicAppearance.type(MimicMemory.active(p))==mob.getType();
        if (NativeDisguise.object(s.id())) return mob instanceof net.minecraft.world.entity.monster.Enemy
            || mob.getType().getCategory()==net.minecraft.world.entity.MobCategory.MONSTER;
        var nativeSpecies=MimicDefinitions.species(mob);
        if (nativeSpecies==null) return false;
        // Retaliation exposes a faction disguise, never the player's own species.
        if (NativeDisguise.same(s.id(),nativeSpecies.id())) return true;
        if (s.has("scare_creeper")&&nativeSpecies.id().equals("creeper")
            ||s.has("scare_phantom")&&nativeSpecies.id().equals("phantom")
            ||s.has("scare_skeleton")&&nativeSpecies.id().equals("skeleton")) return true;
        if (REVEALED.getOrDefault(p,0L)>p.serverLevel().getGameTime()) return false;
        for (String family: new String[]{"undead","illager","village","piglin_faction","spider_faction","ender"})
            if (s.has(family)&&nativeSpecies.has(family)) return true;
        return false;
    }

    static void damage(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var species=active(p);
        if (species==null) return;
        var cause=event.getSource();
        if (species.has("fireproof")&&cause.is(DamageTypeTags.IS_FIRE)
                || (species.has("fallproof")||species.has("fall_weight"))&&cause.is(DamageTypeTags.IS_FALL)
                || species.has("coldproof")&&cause.is(DamageTypeTags.IS_FREEZING)
                || (species.has("swim")||species.has("waterbreath"))&&cause.is(DamageTypeTags.IS_DROWNING)) event.setCanceled(true);
    }

    static void hurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer owner && event.getEntity() instanceof Mob && active(owner)!=null)
            REVEALED.put(owner,owner.serverLevel().getGameTime()+400);
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var species=active(p);
        if (species==null) return;
        var pose=MimicAppearance.posture(MimicMemory.active(p));
        if (species.has("softfall")&&event.getSource().is(DamageTypeTags.IS_FALL)) event.setAmount(event.getAmount()*.2F);
        if ("shell".equals(pose)) {
            if (species.has("shell_guard")||species.has("armored_roll")) event.setAmount(event.getAmount()*.1F);
            if (species.has("turtle_back")||species.has("spike_guard")) event.setAmount(event.getAmount()*.25F);
            if (species.has("shield_guard")&&event.getSource().getSourcePosition()!=null
                && p.getLookAngle().dot(event.getSource().getSourcePosition().subtract(p.position()).normalize())>=0) {
                event.setCanceled(true); return;
            }
        }
        if (event.getAmount()<=0) return;
        long now=p.serverLevel().getGameTime();
        if (NEXT_REACTION.getOrDefault(p,0L)>now) return;
        if (species.has("reactive_ink")) {
            NEXT_REACTION.put(p,now+30);
            MimicEntityCombat.perform(p,MimicMemory.active(p),"glow_ink");
        } else if (species.has("reactive_scatter")) {
            NEXT_REACTION.put(p,now+30);
            MimicEntityCombat.perform(p,MimicMemory.active(p),"scatter");
        }
    }
}

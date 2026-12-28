package com.whitecloud233.modid.omniparticles.variants;

import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.variants.VariantVisuals.Motif;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;

/** A variant lives only for a single (player, dimension, form, exact recipe) tuple.
 * Durations in the source are 30 Hz. Internally all deadlines use 20 Hz world time.
 * Effects never submit another base attack or bypass vanilla invulnerability. */
abstract class VariantRule {
    final ServerPlayer p;
    final Element coat;
    final ServerLevel world;
    final String form;
    private record Touch(int actor, String kind) {}
    private final Map<Touch,Long> gates = new HashMap<>();
    private Vec3 anchor;
    private long since;
    boolean grounded;
    double peak;
    int meleeId;
    long meleeUntil = -1;

    VariantRule(ServerPlayer player, Element element) {
        p = player;
        coat = element;
        world = p.serverLevel();
        form = MorphSessions.current(p).form();
        grounded = p.onGround();
        peak = p.getY();
    }

    abstract double apply(String event, Vec3 at, Vec3 dir, LivingEntity target, double value);
    void close() {}
    boolean silenced(LivingEntity actor, String action) { return false; }

    final long now() { return world.getGameTime(); }
    final String style() { return MorphSessions.current(p).style(); }
    final long after(int sourceTicks) { return now() + ticks(sourceTicks); }
    static int ticks(int sourceTicks) { return (2 * sourceTicks + 2) / 3; }

    final boolean ready(Entity actor, String id) {
        return gates.getOrDefault(new Touch(actor.getId(), id), -1L) <= now();
    }

    final boolean once(Entity actor, String id, int sourceTicks) {
        if (!ready(actor, id)) return false;
        if (gates.size() >= 256) {
            gates.values().removeIf(t -> t <= now());
            if (gates.size() >= 256) return false;
        }
        gates.put(new Touch(actor.getId(), id), after(sourceTicks));
        return true;
    }

    final long stationary() {
        if (anchor == null || p.distanceToSqr(anchor) > .09) {
            anchor = p.position();
            since = now();
        }
        return now() - since;
    }
    final void moved() { anchor = null; }

    final boolean friend(LivingEntity a) {
        if (a == null || a.level() != world || !a.isAlive() || a.isSpectator()) return false;
        return a == p || a.isAlliedTo(p) || p.isAlliedTo(a)
                || a instanceof TamableAnimal pet && pet.isOwnedBy(p)
                || a instanceof Player other && com.whitecloud233.modid.omniparticles.settings.PlayerRelations.friendly(p,other);
    }

    final boolean enemy(LivingEntity a) { return a != null && CombatRelations.eligible(p, a, false); }
    final boolean direct(LivingEntity a) { return a != null && CombatRelations.eligible(p, a, true); }
    final LivingEntity actor(UUID id) {
        return id != null && world.getEntity(id) instanceof LivingEntity a && a.isAlive() ? a : null;
    }
    final double radius(double r) { return r * (.75 + .25 * MorphSessions.current(p).scale()); }

    final List<LivingEntity> nearby(Vec3 at, double r) {
        double reach = radius(r);
        return world.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach),
                a -> !a.isSpectator() && a.isAlive() && a.distanceToSqr(at) <= reach*reach)
                .stream().sorted(Comparator.comparingDouble(a -> a.distanceToSqr(at))).limit(40).toList();
    }

    final List<LivingEntity> foes(Vec3 at, double r) {
        return nearby(at,r).stream().filter(this::enemy).filter(a -> clear(at.add(0,.18,0), a.getBoundingBox().getCenter())).toList();
    }

    final List<LivingEntity> allies(Vec3 at, double r) { return nearby(at,r).stream().filter(this::friend).toList(); }

    final boolean clear(Vec3 a, Vec3 b) {
        return world.hasChunksAt(BlockPos.containing(Math.min(a.x,b.x), Math.min(a.y,b.y), Math.min(a.z,b.z)),
                BlockPos.containing(Math.max(a.x,b.x), Math.max(a.y,b.y), Math.max(a.z,b.z)))
                && world.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }

    final boolean hit(LivingEntity a, double damage) {
        damage *= com.whitecloud233.modid.omniparticles.tuning.Tuning.number(p,"damage");
        return direct(a) && damage > 0 && Double.isFinite(damage) && a.hurt(p.damageSources().indirectMagic(p,p), (float)damage);
    }

    static void effect(LivingEntity a, Holder<MobEffect> effect, int ticks, int power) {
        a.addEffect(new MobEffectInstance(effect, ticks, power, false, true));
    }
    static void slow(LivingEntity a, int ticks, int power) { effect(a, MobEffects.MOVEMENT_SLOWDOWN,ticks,power); }
    static void forget(LivingEntity a) { if (a instanceof Mob mob) mob.setTarget(null); }
    static void blind(LivingEntity a, int ticks) { effect(a, MobEffects.BLINDNESS,ticks,0); forget(a); }
    static void stun(LivingEntity a, int sourceTicks) {
        slow(a,ticks(sourceTicks),6);
        effect(a,MobEffects.WEAKNESS,ticks(sourceTicks),4);
        forget(a);
    }
    final void arc(LivingEntity a, double amount, int duration) {
        if (!direct(a)) return;
        hit(a,amount);
        stun(a,duration);
        aimedArc(p.position(),a.position(),false);
    }

    static Vec3 flat(Vec3 v) { return new Vec3(v.x,0,v.z).normalize(); }
    static void move(Entity a, Vec3 velocity) {
        a.setDeltaMovement(velocity);
        a.hurtMarked = true;
    }
    static void lift(LivingEntity a, double speed) {
        Vec3 v = a.getDeltaMovement();
        if (a.level().noCollision(a, a.getBoundingBox().move(0,Math.min(.25,speed),0)))
            move(a,new Vec3(v.x,speed,v.z));
    }
    static void push(Entity a, Vec3 from, double horizontal, double up) {
        move(a,flat(a.position().subtract(from)).scale(horizontal).add(0,up,0));
    }
    static boolean crosses(LivingEntity a, Vec3 from, Vec3 to, double width) {
        AABB body = a.getBoundingBox().inflate(width);
        return body.contains(from) || body.contains(to) || body.clip(from,to).isPresent();
    }

    final void pull(Vec3 at, double radius, double force, boolean enemies) {
        for (var a : world.getEntities(p, new AABB(at,at).inflate(radius))) {
            if (a.distanceToSqr(at) > radius * radius) continue;
            if (!(a instanceof ItemEntity || a instanceof ExperienceOrb ||
                    enemies && a instanceof LivingEntity l && enemy(l) && l.getBbWidth() <= 1.6 && l.getBbHeight() <= 2.8)) continue;
            if (clear(a.getBoundingBox().getCenter(),at.add(0,.08,0)))
                move(a,at.subtract(a.position()).normalize().scale(force));
        }
    }

    final List<Projectile> shots(Vec3 at, double radius) {
        return world.getEntitiesOfClass(Projectile.class,new AABB(at,at).inflate(radius),
                shot -> shot.getOwner() instanceof LivingEntity owner && enemy(owner) && shot.getDeltaMovement().lengthSqr() > .0001
                        && shot.distanceToSqr(at) <= radius*radius);
    }

    /** Never place proxy blocks or modify unloaded/forbidden terrain. Growth is
     * one native age step and participates in the Forge crop permission hooks. */
    final void grow(Vec3 at, int reach, int limit) {
        var origin = BlockPos.containing(at);
        if (!com.whitecloud233.modid.omniparticles.settings.RoomRules.terrain(p) || !p.getAbilities().mayBuild || !world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) return;
        for (var pos : BlockPos.spiralAround(origin,reach,net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.SOUTH)) {
            if (!world.hasChunkAt(pos) || !world.mayInteract(p,pos)) continue;
            var state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop) || crop.isMaxAge(state)) continue;
            var cell = pos.immutable();
            if (!net.neoforged.neoforge.common.CommonHooks.canCropGrow(world,cell,state,true)) continue;
            if (!world.setBlock(cell,crop.getStateForAge(crop.getAge(state)+1),2)) continue;
            net.neoforged.neoforge.common.CommonHooks.fireCropGrowPost(world,cell,state);
            com.whitecloud233.modid.omniparticles.study.StudyHarvest.accelerated(world,cell);
            if (--limit <= 0) return;
        }
    }

    final void burst(Motif motif, Vec3 origin) { burst(motif,origin,3); }
    final void burst(Motif motif, Vec3 origin, double radius) {
        dispatchVisual(motif,origin,null,radius,1,false);
    }

    final void dispatchVisual(Motif motif, Vec3 origin, Vec3 end, double radius, double power, boolean aimed) {
        VariantVisuals.burst(p,coat,motif,origin,end,radius,power,aimed);
    }

    final void aimedArc(Vec3 from, Vec3 to, boolean aimed) {
        dispatchVisual(Motif.CHAIN_ARC,from,to,3,1,aimed);
    }

    /** Same coordinates as the completed world-space ray, with no arbitrary
     * visual centering smear. A moving effect can't extend through a wall. */
    final Vec3 beamEnd(Vec3 start, Vec3 direction, double reach, boolean throughWater) {
        var projected = start.add(direction.normalize().scale(reach));
        if (!world.hasChunkAt(BlockPos.containing(projected))) return start;
        var hit = world.clip(new ClipContext(start,projected,ClipContext.Block.COLLIDER,
                throughWater ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY,p));
        return hit.getType() == HitResult.Type.MISS ? projected : hit.getLocation();
    }
}

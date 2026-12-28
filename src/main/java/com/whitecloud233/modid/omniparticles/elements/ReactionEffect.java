package com.whitecloud233.modid.omniparticles.elements;

import com.whitecloud233.modid.omniparticles.combat.CombatRelations;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A cast snapshot, shared by immediate and delayed beats. */
record ReactionEffect(ServerPlayer owner, LivingEntity target, ServerLevel level,
                      Reaction reaction, Vec3 at, Vec3 aim, float strength, float reach, double damageScale) {
    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("omniparticles", "reaction"));

    static ReactionEffect capture(ServerPlayer owner, LivingEntity target, Vec3 at,
                                  Reaction reaction, float strength, float reach) {
        return new ReactionEffect(owner, target, owner.serverLevel(), reaction, at,
                flat(owner.getLookAngle(), new Vec3(0,0,1)), strength, reach,
                com.whitecloud233.modid.omniparticles.tuning.Tuning.number(owner, "damage"));
    }

    double radius() { return reaction.radius() * reach; }

    boolean valid() { return owner.level() == level && !owner.isRemoved() && owner.isAlive() && enemy(target); }

    boolean enemy(LivingEntity entity) { return CombatRelations.eligible(owner, entity, false); }

    List<LivingEntity> enemies(Vec3 center, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                victim -> enemy(victim) && victim.distanceToSqr(center) <= radius * radius);
    }

    boolean hit(LivingEntity victim, float amount) {
        amount *= strength * damageScale;
        if (!(amount > 0) || !Float.isFinite(amount) || !enemy(victim)) return false;
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DAMAGE), owner);
        float before = victim.getHealth() + victim.getAbsorptionAmount();
        return victim.hurt(source, amount) && victim.getHealth() + victim.getAbsorptionAmount() < before;
    }

    static Vec3 flat(Vec3 vector, Vec3 fallback) {
        Vec3 flat = vector.multiply(1,0,1);
        return flat.lengthSqr() > 1e-6 ? flat.normalize() : fallback;
    }

    Vec3 endClear(LivingEntity actor, Vec3 requested) {
        // Collision checks must not acquire new chunks. The path uses the actor's real box.
        double length = requested.length();
        if (length < 1e-6) return actor.position();
        Vec3 result = actor.position();
        int steps = (int) Math.ceil(length * 5);
        for (int i = 1; i <= steps; i++) {
            Vec3 delta = requested.scale((double)i / steps);
            AABB box = actor.getBoundingBox().move(delta);
            if (!loaded(box) || !level.getWorldBorder().isWithinBounds(box) || !level.noCollision(actor, box)) break;
            result = actor.position().add(delta);
        }
        return result;
    }

    boolean loaded(AABB box) {
        return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
                && level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.minZ))
                && level.hasChunkAt(BlockPos.containing(box.maxX, box.minY, box.minZ))
                && level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.maxZ))
                && level.hasChunkAt(BlockPos.containing(box.maxX, box.minY, box.maxZ));
    }

    void impulse(LivingEntity actor, Vec3 requested) {
        Vec3 legal = endClear(actor, requested).subtract(actor.position());
        if (legal.lengthSqr() > 1e-6) {
            actor.setDeltaMovement(legal);
            actor.hurtMarked = true;
        }
    }

    void outward(LivingEntity actor, Vec3 origin, double speed, double lift) {
        impulse(actor, flat(actor.position().subtract(origin), aim).scale(speed).add(0,lift,0));
    }
}

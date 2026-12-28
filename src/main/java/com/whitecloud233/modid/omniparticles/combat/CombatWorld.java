package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** One authority for world collision, targeting and confirmed combat receipts. */
public final class CombatWorld {
    private static final ResourceKey<DamageType> BEAM = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("omniparticles", "deconstruct"));

    private static final ResourceKey<DamageType> SEGMENT = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("omniparticles", "organ_segment"));

    public record Trace(Vec3 point, LivingEntity target, BlockHitResult wall, boolean unloaded) {}
    private enum Settlement { NORMAL, PULSE, SEPARATE_CONTACT }

    private CombatWorld() {}

    public static boolean canHit(ServerPlayer owner, LivingEntity target, boolean direct) {
        return CombatRelations.eligible(owner, target, direct);
    }

    public static boolean loaded(ServerPlayer owner, Vec3 start, Vec3 end) {
        // A diagonal can cross two chunk boundaries nearly simultaneously. Check the
        // small chunk rectangle, not a few samples that might skip the corner.
        int ax = BlockPos.containing(start).getX() >> 4, az = BlockPos.containing(start).getZ() >> 4;
        int bx = BlockPos.containing(end).getX() >> 4, bz = BlockPos.containing(end).getZ() >> 4;
        for (int x = Math.min(ax, bx); x <= Math.max(ax, bx); ++x)
            for (int z = Math.min(az, bz); z <= Math.max(az, bz); ++z)
                if (!owner.serverLevel().hasChunk(x, z)) return false;
        return true;
    }

    public static BlockHitResult blockClip(ServerPlayer owner, Vec3 start, Vec3 end) {
        return owner.serverLevel().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
    }

    public static boolean clear(ServerPlayer owner, Vec3 start, Vec3 end) {
        if (!loaded(owner, start, end)) return false;
        if (start.distanceToSqr(end) < 1e-8) return true;
        return blockClip(owner, start, end).getType() == HitResult.Type.MISS;
    }

    /** Clip geometry first, then choose the nearest intersecting body on the visible segment. */
    public static Trace sweep(ServerPlayer owner, Vec3 start, Vec3 end, double margin,
                       boolean direct, Set<UUID> excluded) {
        if (!loaded(owner, start, end)) return new Trace(start, null, null, true);
        var hit = blockClip(owner, start, end);
        var wall = hit.getType() == HitResult.Type.BLOCK ? hit : null;
        Vec3 limit = wall == null ? end : hit.getLocation();
        Vec3 point = limit;
        LivingEntity body = null;
        double best = start.distanceToSqr(limit);
        for (var entity : owner.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(start, limit).inflate(margin + .01))) {
            if (excluded.contains(entity.getUUID()) || !canHit(owner, entity, direct)) continue;
            var box = entity.getBoundingBox().inflate(margin);
            var candidate = box.contains(start) ? start : box.clip(start, limit).orElse(null);
            if (candidate == null || start.distanceToSqr(candidate) >= best) continue;
            // Inflated hitboxes cannot select a target across a wall.
            if (!clear(owner, start, entity.getBoundingBox().getCenter())) continue;
            best = start.distanceToSqr(candidate);
            point = candidate;
            body = entity;
        }
        return new Trace(point, body, body == null ? wall : null, false);
    }

    public static List<LivingEntity> enemies(ServerPlayer owner, Vec3 center, double radius) {
        var accepted = new ArrayList<LivingEntity>();
        for (var target : owner.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(center, center).inflate(radius))) {
            if (canHit(owner, target, false)
                    && target.getBoundingBox().distanceToSqr(center) <= radius * radius
                    && clear(owner, center, target.getBoundingBox().getCenter())) accepted.add(target);
        }
        accepted.sort(Comparator.comparingDouble(e -> e.getBoundingBox().distanceToSqr(center)));
        return accepted.subList(0, Math.min(48, accepted.size()));
    }

    public static LivingEntity aimed(ServerPlayer owner, double reach, double cosine) {
        Vec3 start = owner.getEyePosition(), aim = owner.getLookAngle(), end = start.add(aim.scale(reach));
        LivingEntity picked = null;
        double best = cosine;
        for (var target : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(reach*.34))) {
            if (!canHit(owner, target, true)) continue;
            Vec3 point = center(target), delta = point.subtract(start);
            if (delta.lengthSqr() > reach*reach || delta.lengthSqr() < 1e-8) continue;
            double score = aim.dot(delta.normalize());
            if (score > best && clear(owner, start, point)) {
                picked = target;
                best = score;
            }
        }
        return picked;
    }

    public static Vec3 center(LivingEntity actor) { return actor.getBoundingBox().getCenter(); }

    public static boolean damage(ServerPlayer owner, LivingEntity target, String skill,
                          float amount, Vec3 at, boolean direct, boolean beam) {
        return damage(owner, target, skill, amount, at, direct, beam ? BEAM : null, null, Settlement.NORMAL,
                Tuning.number(owner, "damage"));
    }

    static boolean delayed(ServerPlayer owner, LivingEntity target, String skill,
                           float amount, Vec3 at, boolean direct, CombatTuning cast) {
        return damage(owner, target, skill, amount, at, direct, null, null, Settlement.NORMAL, cast.damageScale());
    }

    public static boolean segment(ServerPlayer owner, LivingEntity target, String skill,
                           float amount, Vec3 at, boolean direct) {
        return damage(owner, target, skill, amount, at, direct, SEGMENT, null, Settlement.NORMAL, Tuning.number(owner, "damage"));
    }

    /** A pre-priced segment. The owning action handles its own element after a confirmed loss. */
    public static boolean pricedSegment(ServerPlayer owner, LivingEntity target, String skill,
                                        float amount, Vec3 at, boolean direct) {
        return damage(owner, target, skill, amount, at, direct, SEGMENT, null, Settlement.SEPARATE_CONTACT, 1);
    }

    static boolean coated(ServerPlayer owner, LivingEntity target, String skill, float unscaled, Vec3 at,
                          boolean direct, boolean separate, CombatTuning cast) {
        return damage(owner,target,skill,cast.damage(unscaled),at,direct,separate ? SEGMENT : null,cast,Settlement.NORMAL,cast.damageScale());
    }

    static boolean gravityPulse(ServerPlayer owner, LivingEntity target, Vec3 at, CombatTuning cast) {
        // Bedrock runs the neutral pull through its segmented settlement, not
        // the normal nova damage path. This call still uses native mitigation,
        // protections, knockback, deaths and Forge hooks like ordinary hits.
        return damage(owner,target,"singularity",cast.damage(2f),at,false,null,cast,Settlement.PULSE,cast.damageScale());
    }

    private static boolean damage(ServerPlayer owner, LivingEntity target, String skill,
                                  float amount, Vec3 at, boolean direct, ResourceKey<DamageType> type,
                                  CombatTuning coating, Settlement settlement, double damageScale) {
        amount *= damageScale;
        if (amount <= 0 || !Float.isFinite(amount) || !canHit(owner, target, direct)) return false;
        DamageSource source = type != null
                ? new DamageSource(owner.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(type), owner)
                : owner.damageSources().playerAttack(owner);
        float before = target.getHealth() + target.getAbsorptionAmount();
        int incomingWindow = target.invulnerableTime;
        if (!target.hurt(source, amount)) return false;
        float lost = before - target.getHealth() - target.getAbsorptionAmount();
        if (!(lost > 0) || !Float.isFinite(lost)) return false;
        // Vanilla's fresh paid hit arms 20 ticks above the >10 rejection
        // cutoff. Retire only that NEW window, before P5 receipt callbacks.
        // Never bypass an existing hit window, a shield, or a mod-granted
        // longer protection; no health/NBT writes or dead-actor mutation.
        if (settlement == Settlement.PULSE && target.isAlive() && incomingWindow <= 10
                && target.invulnerableTime == 20 && target.getLastDamageSource() == source) {
            target.invulnerableTime = incomingWindow;
        }
        NeoForge.EVENT_BUS.post(new CombatHit(owner, target, skill, lost, at, coating,
                settlement == Settlement.SEPARATE_CONTACT));
        return true;
    }

    public static void push(LivingEntity target, Vec3 origin, double strength, double lift) {
        Vec3 away = target.position().subtract(origin).multiply(1, 0, 1).normalize().scale(strength);
        target.push(away.x, lift, away.z);
        target.hurtMarked = true;
    }
}

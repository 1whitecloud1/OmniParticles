package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A locked front: seven frozen wall distances, five moving strips, one contact per enemy. */
final class WingRainSweep {
    private static final double MARGIN = Math.hypot(WingRainRules.HALF_WIDTH, WingRainRules.HALF_HEIGHT);
    private static final int MAX_CANDIDATES = 96;
    private static final float DAMAGE = 14;
    private static final Set<EntityType<?>> GIANTS = Set.of(EntityType.IRON_GOLEM, EntityType.RAVAGER,
            EntityType.GHAST, EntityType.WARDEN, EntityType.ENDER_DRAGON, EntityType.ELDER_GUARDIAN, EntityType.WITHER);

    final Vec3 origin, aim;
    final double reach;
    private final Vec3 side, up;
    private final CombatTuning cast;
    private final double[] stops = new double[WingRainRules.LANES];
    private final Set<UUID> hits = new HashSet<>();
    private double distance;

    WingRainSweep(ServerPlayer owner, Vec3 origin, Vec3 aim, CombatTuning coating) {
        this.origin = origin;
        this.aim = aim;
        // The element was captured on gather, the damage multiplier and range on lock.
        var locked = CombatTuning.now(owner);
        cast = new CombatTuning(coating.element(), coating.strength(), locked.stage(), locked.damageScale());
        double configured = Tuning.number(owner, "rain_range");
        reach = Double.isFinite(configured) ? Mth.clamp(configured, 6, WingRainRules.REACH) : WingRainRules.REACH;
        side = aim.horizontalDistance() > .001 ? new Vec3(aim.z, 0, -aim.x).normalize() : new Vec3(1, 0, 0);
        up = aim.cross(side);
        for (int i = 0; i < stops.length; i++) {
            Vec3 start = origin.add(side.scale(WingRainRules.laneCenter(i)));
            Vec3 end = start.add(aim.scale(reach));
            if (!CombatWorld.loaded(owner, start, end)) continue; // unknown lanes stay closed
            var hit = CombatWorld.blockClip(owner, start, end);
            stops[i] = hit.getType() == HitResult.Type.BLOCK ? Math.min(reach, start.distanceTo(hit.getLocation())) : reach;
        }
    }

    double stop(int lane) { return stops[lane]; }

    private Vec3 contact(AABB body, double end) {
        double depth = body.getCenter().subtract(origin).dot(aim);
        Vec3 axis = origin.add(aim.scale(Mth.clamp(depth, distance, end)));
        Vec3 point = new Vec3(Mth.clamp(axis.x, body.minX, body.maxX), Mth.clamp(axis.y, body.minY, body.maxY),
                Mth.clamp(axis.z, body.minZ, body.maxZ));
        Vec3 delta = point.subtract(origin);
        int lane = WingRainRules.lane(delta.dot(side), delta.dot(up));
        double forward = delta.dot(aim);
        if (lane < 0 || forward < distance || forward > Math.min(end, stops[lane])) return null;
        return delta.lengthSqr() <= (reach + 1) * (reach + 1) ? point : null;
    }

    void advance(ServerPlayer owner, long age) {
        double end = WingRainRules.front(age, reach);
        if (end <= distance || hits.size() >= WingRainRules.MAX_HITS) return;
        Vec3 start = origin.add(aim.scale(distance)), front = origin.add(aim.scale(end));
        var candidates = new ArrayList<LivingEntity>();
        owner.serverLevel().getEntities(EntityTypeTest.forClass(LivingEntity.class), new AABB(start, front).inflate(MARGIN),
                actor -> !hits.contains(actor.getUUID()) && CombatWorld.canHit(owner, actor, false), candidates, MAX_CANDIDATES);
        for (var actor : candidates) {
            Vec3 point = contact(actor.getBoundingBox(), end);
            // Also test actual cover between lane centres and walls placed since the chime.
            if (point == null || !CombatWorld.clear(owner, origin, point) || !hits.add(actor.getUUID())) continue;
            if (CombatWorld.coated(owner, actor, "wings_rain", DAMAGE, point, false, false, cast)
                    && actor.isAlive() && actor.level() == owner.level() && !GIANTS.contains(actor.getType())
                    && actor.getBbWidth() <= 1.8f && actor.getBbHeight() <= 3) {
                SpecialMotion.velocity(actor, new Vec3(.95 * aim.x, Math.max(.16, .95 * aim.y), .95 * aim.z));
            }
            if (hits.size() >= WingRainRules.MAX_HITS) break;
        }
        distance = end;
    }
}

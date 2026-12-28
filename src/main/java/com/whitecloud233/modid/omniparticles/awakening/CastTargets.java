package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Loaded-world queries for a single owner. Only the current basic attack can supply a direct target. */
final class CastTargets {
    private static final Set<EntityType<?>> GIANTS = Set.of(EntityType.IRON_GOLEM, EntityType.RAVAGER,
            EntityType.GHAST, EntityType.WARDEN, EntityType.ENDER_DRAGON, EntityType.ELDER_GUARDIAN, EntityType.WITHER);
    private final ServerPlayer p;

    CastTargets(ServerPlayer p) { this.p = p; }

    static boolean movable(LivingEntity a) {
        return !(a instanceof Player) && !a.isPassenger() && !a.isVehicle()
                && !GIANTS.contains(a.getType()) && a.getBbWidth() <= 1.8 && a.getBbHeight() <= 3;
    }

    boolean eligible(LivingEntity actor, boolean direct) {
        return actor != null && CombatWorld.canHit(p, actor, direct) && CombatWorld.loaded(p, actor.position(), actor.position());
    }

    CombatWorld.Trace ray(double reach, double margin, boolean direct) {
        Vec3 start = p.getEyePosition();
        return CombatWorld.sweep(p, start, start.add(p.getLookAngle().scale(reach)), margin, direct, Set.of());
    }

    record Focus(LivingEntity actor, Vec3 point) {}

    Focus focus(double reach) {
        var ray = ray(reach, 0, false);
        var actor = ray.target();
        if (actor == null && !ray.unloaded()) {
            var aligned = along(p.getEyePosition(), ray.point(), .86, reach + .5);
            if (!aligned.isEmpty()) actor = aligned.get(0);
        }
        return new Focus(actor, actor == null ? ray.point() : actor.position());
    }

    Vec3 rayEnd(double reach) {
        Vec3 start = p.getEyePosition(), end = start.add(p.getLookAngle().scale(reach));
        return CombatWorld.loaded(p, start, end) ? CombatWorld.blockClip(p, start, end).getLocation() : start;
    }

    boolean seen(LivingEntity actor, Vec3 start, double reach) {
        Vec3 point = CombatWorld.center(actor);
        return start.distanceToSqr(point) <= reach * reach && CombatWorld.clear(p, start, point);
    }

    List<LivingEntity> nearby(Vec3 at, double radius) {
        if (!CombatWorld.loaded(p, at, at)) return List.of();
        var enemies = CombatWorld.enemies(p, at.add(0, .9, 0), radius);
        return enemies.subList(0, Math.min(40, enemies.size()));
    }

    static boolean onLine(Vec3 v, Vec3 start, Vec3 end, double width) {
        Vec3 span = end.subtract(start);
        double t = v.subtract(start).dot(span) / Math.max(.00001, span.lengthSqr());
        return v.distanceToSqr(start.lerp(end, Math.max(0, Math.min(1, t)))) <= width * width;
    }

    List<LivingEntity> along(Vec3 start, Vec3 end, double width, double reach) {
        var result = new ArrayList<LivingEntity>();
        if (start.distanceToSqr(end) > 48 * 48 || !CombatWorld.loaded(p, start, end)) return result;
        for (var a : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(width))) {
            if ((onLine(a.position(), start, end, width) || onLine(CombatWorld.center(a), start, end, width)
                    || onLine(a.getEyePosition(), start, end, width)) && eligible(a, false) && seen(a, start, reach)) result.add(a);
        }
        result.sort(Comparator.comparingDouble(a -> a.distanceToSqr(start)));
        if (result.size() > 40) result.subList(40, result.size()).clear();
        return result;
    }

    boolean cut(Vec3 start, Vec3 end, double width, Collection<LivingEntity> victims) {
        if (start.distanceToSqr(end) > 48 * 48 || !CombatWorld.clear(p, start, end)) return false;
        victims.addAll(along(start, end, width, 50));
        return true;
    }

    List<LivingEntity> melee(Vec3 end, double reach, double width, LivingEntity direct) {
        Vec3 start = p.getEyePosition();
        if (start.distanceToSqr(end) < 1e-8) return new ArrayList<>();
        var result = along(start, end, width, reach + 1);
        if (eligible(direct, true) && seen(direct, start, reach + 1)) {
            result.remove(direct);
            result.add(0, direct);
        }
        return result;
    }
}

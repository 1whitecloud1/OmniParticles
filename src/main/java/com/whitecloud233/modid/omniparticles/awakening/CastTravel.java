package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.ScoutTravel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A body sweep is distinct from an attack ray: even a narrow form must fit for the whole trip. */
final class CastTravel {
    private CastTravel() {}

    static boolean fits(ServerPlayer p, LivingEntity body, Vec3 at) {
        var level = p.serverLevel();
        var box = body.getBoundingBox().move(at.subtract(body.position())).deflate(1e-5);
        return body.level() == level && box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
                && level.getWorldBorder().isWithinBounds(box)
                && CombatWorld.loaded(p, new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.maxY, box.maxZ))
                && !level.getBlockCollisions(body, box).iterator().hasNext();
    }

    static Vec3 sweep(ServerPlayer p, LivingEntity body, Vec3 goal) {
        return sweepFrom(p, body, body.position(), goal);
    }

    static Vec3 sweepFrom(ServerPlayer p, LivingEntity body, Vec3 from, Vec3 goal) {
        Vec3 last = from;
        double distance = from.distanceTo(goal);
        if (!(distance <= 16.001)) return from;
        int n = Math.max(1, (int)Math.ceil(distance / .18));
        for (int i = 1; i <= n; i++) {
            Vec3 step = i == n ? goal : from.lerp(goal, i / (double)n);
            if (!fits(p, body, step)) break;
            last = step;
        }
        return last;
    }

    static Vec3 safe(ServerPlayer p, Vec3 point, double reach) {
        Vec3 at = ScoutTravel.ground(p, point, reach);
        return at != null && CombatWorld.clear(p, p.getEyePosition(), at.add(0, .5, 0)) ? at : null;
    }

    static Vec3 trail(ServerPlayer p, Vec3 end, double reach) {
        Vec3 from = p.position(), axis = end.subtract(from).normalize();
        int n = (int)(2 * Math.min(reach, from.distanceTo(end)));
        for (int i = n; i >= 2; --i) {
            Vec3 at = safe(p, from.add(axis.scale(i * .5)), reach);
            if (at != null && at.distanceToSqr(from) >= .9 && sweep(p, p, at).equals(at)) return at;
        }
        return null;
    }

    static boolean place(ServerPlayer p, LivingEntity actor, Vec3 goal) {
        if (goal == null || !actor.isAlive() || actor.isPassenger() || actor.isVehicle() || !fits(p, actor, goal)) return false;
        if (actor == p) {
            if (p.connection == null || p.isSleeping() || p.isChangingDimension()) return false;
            p.connection.teleport(goal.x, goal.y, goal.z, p.getYRot(), p.getXRot());
        } else actor.teleportTo(goal.x, goal.y, goal.z);
        if (actor.position().distanceToSqr(goal) > .001) return false;
        actor.fallDistance = 0;
        velocity(actor, Vec3.ZERO);
        return true;
    }

    static void velocity(LivingEntity actor, Vec3 value) {
        if (actor.getDeltaMovement().distanceToSqr(value) < 1e-8) return;
        actor.setDeltaMovement(value);
        actor.hurtMarked = true;
    }
}

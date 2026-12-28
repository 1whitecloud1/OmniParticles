package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Server geometry and movement gates shared by organs and mobility skills. */
final class SpecialMotion {
    static final int JUMP = 16, CROUCH = 32;
    private SpecialMotion() {}
    static int ticks(int source) { return (source * 2 + 2) / 3; }
    static long now(ServerPlayer player) { return player.serverLevel().getGameTime(); }

    static Vec3 flat(Vec3 vector) { return vector.multiply(1, 0, 1).normalize(); }
    static Vec3 forward(ServerPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }
    static Vec3 steer(ServerPlayer player, int bits, boolean defaultForward) {
        Vec3 front = forward(player);
        int x = ((bits & 8) != 0 ? 1 : 0) - ((bits & 4) != 0 ? 1 : 0),
                z = ((bits & 1) != 0 ? 1 : 0) - ((bits & 2) != 0 ? 1 : 0);
        if (x == 0 && z == 0) return defaultForward ? front : Vec3.ZERO;
        return front.scale(z).add(front.z*x, 0, -front.x*x).normalize();
    }

    static boolean allowed(ServerPlayer player) {
        var state = MorphSessions.current(player);
        if (state.nativeBody() || player.isPassenger() || player.isChangingDimension()
                || player.isSleeping() || player.isFallFlying() || player.getAbilities().flying
                || player.onClimbable() || "boat".equals(state.form())) return false;
        return !("braced".equals(state.style()) || "wall".equals(state.style())
                || "spread".equals(state.style()) && "puddle".equals(state.form()));
    }

    static boolean faces(ServerPlayer player, Vec3 origin, double cosine) {
        return origin != null && forward(player).dot(flat(origin.subtract(player.position()))) > cosine;
    }

    static boolean fits(ServerPlayer owner, LivingEntity actor, Vec3 from, Vec3 to) {
        var box = actor.getBoundingBox().move(to.subtract(actor.position())).deflate(1e-5);
        return CombatWorld.loaded(owner, from, to)
                && CombatWorld.loaded(owner, new Vec3(box.minX,box.minY,box.minZ), new Vec3(box.maxX,box.maxY,box.maxZ))
                && owner.level().getWorldBorder().isWithinBounds(box)
                && box.minY >= owner.level().getMinBuildHeight() && box.maxY <= owner.level().getMaxBuildHeight()
                && !owner.serverLevel().getBlockCollisions(actor, box).iterator().hasNext();
    }

    /** Colliding movement is truncated at the last safe point; never loads chunks or moves blocks. */
    static Vec3 sweep(ServerPlayer owner, LivingEntity actor, Vec3 from, Vec3 to) {
        int n = Math.min(128, Math.max(1, (int)Math.ceil(from.distanceTo(to) * 4)));
        Vec3 last = from;
        for (int i = 1; i <= n; i++) {
            Vec3 step = from.lerp(to, i / (double)n);
            if (!fits(owner, actor, last, step)) break;
            last = step;
        }
        return last;
    }

    static void velocity(net.minecraft.world.entity.Entity actor, Vec3 value) {
        if (actor.getDeltaMovement().distanceToSqr(value) < 1e-7) return;
        actor.setDeltaMovement(value);
        actor.hurtMarked = true;
    }

    static void place(LivingEntity actor, Vec3 target) {
        if (actor instanceof ServerPlayer player) player.connection.teleport(target.x,target.y,target.z,
                player.getYRot(),player.getXRot());
        else actor.teleportTo(target.x,target.y,target.z);
    }
}

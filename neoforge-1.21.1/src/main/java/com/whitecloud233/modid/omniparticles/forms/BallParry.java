package com.whitecloud233.modid.omniparticles.forms;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Short-lived, server-owned defensive ball state; ordinary rolling never arms it. */
final class BallParry {
    // The source spike window is 120 Bedrock script ticks at 30 Hz.
    private static final int SPIKE_TICKS = 80;
    private static final int CONTACT_GRACE_TICKS = 10;
    private static final int MAX_RECENT_ARROWS = 64;
    private final Map<UUID, Long> recent = new HashMap<>();
    private long until;
    private ResourceKey<Level> dimension;

    void enter(ServerPlayer player, boolean bracedHandoff) {
        var currentDimension = player.level().dimension();
        if (!currentDimension.equals(dimension)) recent.clear();
        dimension = currentDimension;
        until = bracedHandoff ? player.level().getGameTime() + SPIKE_TICKS : 0;
    }

    boolean reflect(ServerPlayer player, Projectile shot) {
        long now = player.level().getGameTime();
        if (dimension == null || !dimension.equals(player.level().dimension()) || now >= until
                || !player.isAlive() || player.isSpectator() || player.level() != shot.level() || shot.isRemoved()
                || (shot.getType() != EntityType.ARROW && shot.getType() != EntityType.SPECTRAL_ARROW)) return false;
        var owner = shot.getOwner();
        if (owner == player || (owner instanceof LivingEntity living && FormPhysics.friend(player, living))) return false;
        recent.values().removeIf(deadline -> deadline <= now);
        if (recent.containsKey(shot.getUUID())) return true;  // Same contact cannot reflect or reward twice.
        if (recent.size() >= MAX_RECENT_ARROWS) return false;

        Vec3 incoming = shot.getDeltaMovement();
        double speedSquared = incoming.lengthSqr();
        if (!Double.isFinite(speedSquared) || speedSquared <= 1e-8) return false;
        Vec3 reflected = new Vec3(-incoming.x, Math.abs(incoming.y) + .25, -incoming.z);
        shot.setDeltaMovement(reflected);
        shot.hurtMarked = true;
        recent.put(shot.getUUID(), now + CONTACT_GRACE_TICKS);
        if (owner instanceof LivingEntity living && FormPhysics.validTarget(player, living, false))
            Forms.formCredit(player, 30, true);
        FormShaderCues.parry(player, incoming, true);
        return true;
    }
}

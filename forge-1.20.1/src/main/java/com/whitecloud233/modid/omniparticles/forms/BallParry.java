package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** A server-only handoff. Neither a saved pose nor repeatedly rolling can arm a sphere. */
final class BallParry {
    // Bedrock: 120 and 15 frames at 30 Hz, respectively.
    private static final int WINDOW_TICKS = 80, REENTRY_TICKS = 10;
    private static final int MAX_RECENT_ARROWS = 64;
    private final Map<UUID, Long> reflected = new HashMap<>();
    private long until = -1;

    void changed(MorphSessions.Change change, SolidMotion solid) {
        // This runs only on committed form changes, before the cube releases its anchor.
        ServerPlayer player = change.player();
        boolean armed = BaseForm.CUBE.id().equals(change.before().form())
                && "braced".equals(change.before().style())
                && BaseForm.BALL.id().equals(change.after().form())
                && solid.supportedBrace(player);
        until = armed ? player.level().getGameTime() + WINDOW_TICKS : -1;
    }

    boolean reflect(ServerPlayer player, Projectile shot) {
        long now = player.level().getGameTime();
        if (now >= until || !player.isAlive() || player.isSpectator() || player.isChangingDimension()
                || !BaseForm.BALL.id().equals(MorphSessions.current(player).form())
                || !(shot instanceof AbstractArrow arrow) || !arrow.isAlive() || arrow.level() != player.level()
                || (arrow.getType() != EntityType.ARROW && arrow.getType() != EntityType.SPECTRAL_ARROW)) return false;

        reflected.values().removeIf(deadline -> deadline <= now);
        if (reflected.containsKey(arrow.getUUID())) return true;
        if (reflected.size() >= MAX_RECENT_ARROWS) return false;
        LivingEntity source = arrow.getOwner() instanceof LivingEntity living ? living : null;
        // Direct eligibility permits neutral shooters but never a protected player, ally or pet.
        if (source != null && !FormPhysics.validTarget(player, source, true)) return false;

        Vec3 incoming = arrow.getDeltaMovement();
        double speedSquared = incoming.lengthSqr();
        if (!Double.isFinite(speedSquared) || speedSquared <= 1e-8) return false;
        Vec3 outgoing = new Vec3(-incoming.x, Math.abs(incoming.y) + .25, -incoming.z);
        arrow.setDeltaMovement(outgoing);
        if (!outgoing.equals(arrow.getDeltaMovement())) return false;
        arrow.hasImpulse = true;
        arrow.hurtMarked = true;
        reflected.put(arrow.getUUID(), now + REENTRY_TICKS);
        if (source != null && FormPhysics.validTarget(player, source, false)) Forms.formCredit(player, 30, true);
        FormShaderCues.parry(player, incoming, true);
        return true;
    }
}

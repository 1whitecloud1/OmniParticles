package com.whitecloud233.modid.omniparticles.mimic;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Watching works before the first bind. Only a witnessed break disables it until a new bind. */
final class MimicCreaking {
    private static final Map<ServerPlayer, Gaze> ACTIVE = new WeakHashMap<>();
    private static final class Gaze {
        final ServerLevel level;
        BlockPos heart;
        boolean broken, frozen;
        long pounceUntil;
        Gaze(ServerLevel level) { this.level = level; }
    }

    private MimicCreaking() {}

    private static Gaze state(ServerPlayer p) {
        var gaze = ACTIVE.get(p);
        if (gaze == null || gaze.level != p.serverLevel()) {
            gaze = new Gaze(p.serverLevel());
            ACTIVE.put(p, gaze);
        }
        return gaze;
    }

    static void clear(ServerPlayer p) { ACTIVE.remove(p); }

    static boolean frozen(ServerPlayer p) {
        var gaze = ACTIVE.get(p);
        return gaze != null && gaze.frozen && gaze.level == p.serverLevel() && !p.isPassenger();
    }

    static boolean bind(ServerPlayer p) {
        var hit = MimicSampling.aimedBlock(p);
        if (hit == null || p.getEyePosition().distanceToSqr(hit.getLocation()) > 25
                || MimicSampling.target(p, 5, true, Entity::isPickable) != null) return false;
        var pos = hit.getBlockPos();
        var level = p.serverLevel();
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getBlockState(pos).is(MimicLaterItems.heart)) return false;
        var gaze = state(p);
        gaze.heart = pos.immutable();
        gaze.broken = false;
        link(p, gaze);
        MimicSampling.notify(p, "mimic.omniparticles.heart.bound");
        return true;
    }

    static boolean pounce(ServerPlayer p, Vec3 forward) {
        var gaze = state(p);
        if (gaze.frozen || !gaze.broken && watched(p) || !MimicMobility.launch(p, forward.scale(.84).add(0, .52, 0)))
            return false;
        gaze.pounceUntil = gaze.level.getGameTime() + 18;
        return true;
    }

    static void tick(ServerPlayer p, CompoundTag form, long now) {
        var gaze = state(p);
        if (gaze.heart != null && gaze.level.hasChunkAt(gaze.heart)
                && !gaze.level.getBlockState(gaze.heart).is(MimicLaterItems.heart)) {
            gaze.heart = null;
            gaze.broken = true;
            MimicSampling.notify(p, "mimic.omniparticles.heart.broken");
        }
        boolean watching = !gaze.broken && !p.isPassenger() && !p.isVehicle() && watched(p);
        boolean rest = "rest".equals(MimicAppearance.posture(form));
        if (watching) {
            if (!rest && !MimicMobility.stance(p, form, "rest")) return;
            if (!gaze.frozen || gaze.heart != null && now % 30 == 0) link(p, gaze);
            gaze.frozen = true;
            gaze.pounceUntil = 0;
            return;
        }
        if (rest) MimicMobility.stance(p, form, "");
        if (gaze.frozen) MimicHabitat.grant(p, MobEffects.MOVEMENT_SPEED, 40, 1);
        gaze.frozen = false;
        if (now < gaze.pounceUntil && !p.isPassenger()) {
            var eye = p.getEyePosition();
            var target = CombatWorld.sweep(p, eye, eye.add(p.getLookAngle().scale(2)), .05, true, Set.of()).target();
            if (target != null && MimicEntityCombat.hit(p, target, "pounce", 8, .6, p.damageSources().playerAttack(p)))
                gaze.pounceUntil = 0;
        }
    }

    private static boolean watched(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        int checked = 0;
        for (ServerPlayer q : p.serverLevel().players()) {
            if (q == p || !q.isAlive() || q.isSpectator() || q.isSleeping() || q.getEyePosition().distanceToSqr(eye) > 24 * 24)
                continue;
            if (++checked > 24) break;
            var from = q.getEyePosition();
            if (q.getLookAngle().dot(eye.subtract(from).normalize()) >= .94 && CombatWorld.clear(q, from, eye)) return true;
        }
        return false;
    }

    private static void link(ServerPlayer p, Gaze gaze) {
        var start = p.getBoundingBox().getCenter();
        if (gaze.heart == null || !gaze.heart.closerToCenterThan(start, 32) || !gaze.level.hasChunkAt(gaze.heart)) {
            gaze.level.sendParticles(ParticleTypes.WAX_ON, start.x, start.y, start.z, 7, .2, .55, .2, .03);
            return;
        }
        for (int i = 0; i <= 12; i++) {
            var point = start.lerp(Vec3.atCenterOf(gaze.heart), i / 12.);
            gaze.level.sendParticles(ParticleTypes.WAX_ON, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }
}

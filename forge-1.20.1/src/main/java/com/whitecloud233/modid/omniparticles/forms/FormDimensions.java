package com.whitecloud233.modid.omniparticles.forms;

import com.whitecloud233.modid.omniparticles.form.MorphState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class FormDimensions {
    private FormDimensions() {}

    static float effectiveScale(Player player, MorphState state) {
        if (Float.compare(state.scale(), 1f) != 0) return state.scale();
        double value = player instanceof ServerPlayer server ? FormGrowth.actual(server, state) : Forms.clientGrowth(player, state);
        return Double.isFinite(value) ? (float) Math.max(1, Math.min(3.4, value)) : 1f;
    }

    static EntityDimensions dimensions(Player player, MorphState state, Pose pose) {
        return dimensionsAtScale(player, state, pose, effectiveScale(player, state));
    }

    private static EntityDimensions dimensionsAtScale(Player player, MorphState state, Pose pose, float scale) {
        BaseForm form = BaseForm.byId(state.form());
        if (form == null) return null;
        if (form == BaseForm.HUMAN) return player.getDimensions(pose).scale(scale);
        BaseForm.Body body = form.shape(state.style());
        return EntityDimensions.scalable(body.width() * scale, body.height() * scale);
    }

    static float eyeHeight(Player player, MorphState state, Pose pose) {
        BaseForm form = BaseForm.byId(state.form());
        if (form == null) return Float.NaN;
        float scale = effectiveScale(player, state);
        if (form == BaseForm.HUMAN) {
            return player.getStandingEyeHeight(pose, player.getDimensions(pose)) * scale;
        }
        return form.shape(state.style()).eye() * scale;
    }

    static AABB box(Player player, MorphState candidate, Vec3 feet) {
        EntityDimensions dims = dimensions(player, candidate, Pose.STANDING);
        return (dims == null ? player.getDimensions(Pose.STANDING) : dims).makeBoundingBox(feet);
    }

    static AABB boxAtScale(Player player, MorphState state, Vec3 feet, float scale) {
        EntityDimensions dims = dimensionsAtScale(player, state, Pose.STANDING, scale);
        return (dims == null ? player.getDimensions(Pose.STANDING) : dims).makeBoundingBox(feet);
    }

    static boolean loaded(Level level, AABB box) {
        return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
            && level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.minZ))
            && level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.maxZ))
            && level.hasChunkAt(BlockPos.containing(box.maxX, box.minY, box.minZ))
            && level.hasChunkAt(BlockPos.containing(box.maxX, box.minY, box.maxZ));
    }

    static boolean clear(Player player, AABB candidate) {
        Level level = player.level();
        return loaded(level, candidate) && level.getWorldBorder().isWithinBounds(candidate)
            && level.noCollision(player, candidate.deflate(1e-5));
    }

    static boolean clear(Player player, MorphState candidate) {
        return clear(player, box(player, candidate, player.position()));
    }

    static boolean supported(Player player, Vec3 feet) {
        AABB step = player.getBoundingBox().move(feet.subtract(player.position())).move(0, -.075, 0);
        return loaded(player.level(), step) && !player.level().noCollision(player, step);
    }

    static boolean swept(Player player, AABB body, Vec3 step) {
        if (!loaded(player.level(), body.expandTowards(step))) return false;
        int probes = Math.max(1, (int)Math.ceil(step.length() / .18));
        for (int i = 1; i <= probes; i++) {
            if (!clear(player, body.move(step.scale(i / (double)probes)))) return false;
        }
        return true;
    }
}

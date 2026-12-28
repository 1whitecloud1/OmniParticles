package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** Recorded first-person pass for the gauntlet, star river and lattice. The server owns every anchor. */
final class AwakeningArena {
    private AwakeningArena() {}

    static int row(AwakeningCast cast, AwakeningCast.Pose pose, int follow, double now) {
        if (follow >= 0) return AwakeningScore.RETURN + follow;
        if (pose.action() == AwakeningCast.IDLE) return Math.max(0, (int)((now - cast.changed) * 3)) % 90;
        if (pose.action() == AwakeningCast.END) return cast.finishRow(now, true);
        return pose.row();
    }

    static Vec3 aim(AwakeningCast cast, int action, Vec3 eye, Vec3 foot) {
        if (cast.route != StudyPath.ARMS || cast.locked.isEmpty() || action != 1 && action != 2) return cast.goal;
        Vec3 hit = cast.locked.get(0), ray = cast.goal.subtract(eye);
        double distance = hit.subtract(eye).dot(ray);
        if (action == 1 && ray.lengthSqr() > .01 && distance > 0)
            return eye.add(ray.scale(Math.min(1., distance / ray.lengthSqr())));
        return action == 2 && Math.abs(hit.y - foot.y) < .35 ? hit.add(0, 1.1, 0) : hit;
    }

    static void draw(AbstractClientPlayer player, AwakeningCast cast, int action, int row, Matrix4f view,
                     Matrix4f projection, Vec3 camera, Vec3 foot, Vec3 aim, double now) {
        var shader = program("arena");
        var score = AwakeningScore.get(cast.route);
        var mc = Minecraft.getInstance();
        var base = action == 3 ? cast.origin : foot;
        var aimWord = shader.safeGetUniform("Aim");
        if (cast.route == StudyPath.LAW && (action == 1 || action == 2)) {
            // Remove the tilt already present in the recording before applying the real cast's direction.
            base = cast.fieldAnchor(foot);
            float yaw = cast.fieldHeading(player.getYRot()) * Mth.DEG_TO_RAD;
            float side = cast.tiltDirection();
            float baked = AwakeningCast.tiltAt((row - (action == 1 ? 90 : 174)) / 60. + (action == 2 ? 1.3 : 0));
            aimWord.set(-Mth.sin(yaw), cast.tilt(now) * side - baked, Mth.cos(yaw), side);
        } else {
            Vec3 relative = aim.subtract(base);
            boolean follow = cast.route == StudyPath.ARMS && action >= 1 && action <= 3 && !aim.equals(cast.origin);
            aimWord.set((float)relative.x, (float)relative.y, (float)relative.z, follow ? 1f : 0f);
        }
        matrices(shader, AwakeningBody.translated(view, base.subtract(camera)), projection);
        shader.safeGetUniform("Scene").set((float)row, Math.abs(projection.m00() / projection.m11()),
                (float)cast.route.ordinal() + 1, action);
        shader.setSampler("Sampler0", sheet("arena_" + cast.route.id()));
        shader.setSampler("Sampler1", sheet("stage_luma"));
        layer(shader, 0, 1, TAGGED);
        shader.setSampler("Sampler1", mc.getTextureManager().getTexture(player.getSkinTextureLocation()).getId());
        layer(shader, 2, score.cells(row, 1), TAGGED);
        layer(shader, 3, score.cells(row, 3), TAGGED);
        layer(shader, 4, score.cells(row, 2), GLOW);
        if (action == 4) {
            layer(shader, 1, score.cells(row, 0), TAGGED);
            AwakeningParticles.carry(score, row, projection);
        }
    }

    private static void layer(ShaderInstance shader, int layer, int count, int blend) {
        if (count <= 0) return;
        int cells = count <= 1 ? 1 : count <= 96 ? 96 : count <= 432 ? 432 : count <= 864 ? 864
                : count <= 1728 ? 1728 : count <= 3456 ? 3456 : count <= 5184 ? 5184 : 7168;
        shader.safeGetUniform("Layer").set((float)layer);
        AwakeningPrograms.draw(shader, cells, blend);
    }
}

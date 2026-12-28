package com.whitecloud233.modid.omniparticles.awakening.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Samples the exported eye, target, up vector and lens. Never turns the player or changes options. */
final class AwakeningHandoff {
    record Shot(Vec3 offset, float yaw, float pitch, float roll, double fov, float blend, int index) {}

    private final AwakeningScore score;
    private final float heading;

    private AwakeningHandoff(AwakeningScore score, float heading) {
        this.score = score;
        this.heading = heading;
    }

    static AwakeningHandoff prepare(LocalPlayer player, AwakeningScore score) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        if (!available(mc, player, camera) || player.getLookAngle().horizontalDistanceSqr() < .002
                || player.position().distanceToSqr(camera.getPosition()) > 9) return null;
        return new AwakeningHandoff(score, camera.getYRot());
    }

    static boolean available(Minecraft mc, LocalPlayer player, Camera camera) {
        return player != null && player == mc.player && player.isAlive() && !player.isSleeping()
                && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == player
                && camera == mc.gameRenderer.getMainCamera();
    }

    Shot sample(double age) { return sample(score, score.follow(age), heading); }

    static Shot sample(AwakeningScore score, double k, float heading) {
        double x = score.sample(k, 0), y = score.sample(k, 1), z = score.sample(k, 2);
        double a = score.sample(k, 3) - x, b = score.sample(k, 4) - y, c = score.sample(k, 5) - z;
        double u = score.sample(k, 6), v = score.sample(k, 7), w = score.sample(k, 8);
        double turn = Math.atan2(a, c);
        double roll = Math.atan2(u * Math.cos(turn) - w * Math.sin(turn), v);
        double angle = Math.toRadians(-heading);
        double sin = Math.sin(angle), cos = Math.cos(angle);
        Vec3 offset = new Vec3(cos * x + sin * z, y, cos * z - sin * x);
        float t = Mth.clamp((float) ((k - 32) / 14.), 0, 1);
        return new Shot(offset, heading - (float) Math.toDegrees(turn),
                (float) -Math.toDegrees(Math.atan2(b, Math.hypot(a, c))), (float) Math.toDegrees(roll),
                score.sample(k, 9), t * t * (3 - 2 * t), (int) k);
    }
}

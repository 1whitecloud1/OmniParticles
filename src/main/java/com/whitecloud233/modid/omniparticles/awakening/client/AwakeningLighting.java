package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Resolve camera-relative lamps and strike centres without mutating the shared 24-bit cue tables. */
record AwakeningLighting(int route, int row, int lens, int grade, int flash, int burst, int rim, int tint,
                         int profile, int impulse, int center, int lamp) {
    static AwakeningLighting project(AwakeningCast cast, int action, int row, Vec3 foot, Vec3 eye,
                                       Matrix4f view, Matrix4f projection, boolean recorded, Vec3 aim) {
        var score = AwakeningScore.get(cast.route);
        double height = switch (cast.route) {
            case ARMS -> 1.3;
            case MOTION -> 1.52;
            case LAW -> 1.08;
            case CRAFT -> 3.2;
            case BIO -> 2.6;
            case ECHO -> 1.25;
        };
        Vec3 point = recorded ? aim : cast.route == StudyPath.ARMS
                ? new Vec3(aim.x, Math.max(aim.y, foot.y + height), aim.z) : aim.add(0, height, 0);
        Vec3 delta = point.subtract(eye);
        var camera = view.transform(new Vector4f((float)delta.x, (float)delta.y, (float)delta.z, 1));
        int lamp = -1;
        if (cast.route == StudyPath.ARMS && action > 0 && action < 4 && !cast.goal.equals(cast.origin))
            lamp = pack(camera.x, camera.y, -camera.z);
        var clip = projection.transform(camera);
        float x = .5f, y = .5f;
        if (clip.w >= .1f && (!score.rite || row >= AwakeningScore.CONTACT && row < 412)) {
            x = Mth.clamp(.5f + .5f * clip.x / clip.w, .02f, .98f);
            y = Mth.clamp(.5f + .5f * clip.y / clip.w, .02f, .98f);
        }
        return resolve(score, row, recorded, x, y, lamp);
    }

    static AwakeningLighting resolve(AwakeningScore score, int row, boolean recorded, float x, float y, int lamp) {
        int burst = score.light(row, 3), tint = score.light(row, 5), profile = score.light(row, 6);
        int center = Math.round(4095 * x) + 4096 * Math.round(4095 * y);
        if (recorded) center = score.light(row, 8);
        else if (burst != 0) {
            int age = score.rite ? burst : burst >>> 16;
            burst = Math.round(255 * x) + 256 * Math.round(255 * y) + 65536 * age;
        }
        if (score.rite) lamp = 0;
        else {
            if (lamp < 0 || !(row >= 288 && row < 490 || profile >= 65536 * 108)) lamp = score.light(row, 9);
            if (!recorded) tint = (int)Math.round(255 * (1 - .6 * Math.min(1., dim(row)))) * 65793;
        }
        return new AwakeningLighting(score.route.ordinal() + 1, row, score.light(row, 0), score.light(row, 1),
                score.light(row, 2), burst, score.light(row, 4), tint, profile, score.light(row, 7), center, lamp);
    }

    boolean idle() { return row < 90 && lens == 0 && flash == 0 && burst == 0 && (impulse & 255) == 0; }

    void apply(ShaderInstance shader, Matrix4f projection) {
        shader.safeGetUniform("Score").set((float)route, row, lens, grade);
        shader.safeGetUniform("Lighting").set((float)flash, burst, rim, tint);
        shader.safeGetUniform("Strike").set((float)profile, impulse, center, lamp);
        // Java's near plane and FOV differ from the source. Reconstruct positive view z from its actual matrix.
        shader.safeGetUniform("Depth").set((1 - projection.m22()) * .5f, -.5f * projection.m32(),
                2f / Math.abs(projection.m00()), 2f / Math.abs(projection.m11()));
    }

    private static int pack(float right, float up, float forward) {
        return octet(128 + right * 16) + 256 * octet(128 + up * 16) + 65536 * octet(16 + forward * 8);
    }
    private static int octet(float n) { return Mth.clamp(Math.round(n), 0, 255); }
    private static double dim(int row) {
        double t = (Math.min(row, 342) + Math.max(0, row - 357)) / 60.;
        if (row < 90) return .24 + .51 * smooth(0, .84, t);
        if (row < 288) return .75 + .46 * (1 - smooth(.34, 1.36, t - (row < 174 ? 1.5 : 2.9)));
        return .42 + 1.13 * smooth(-.44, .62, t - 4.8) * (1 - smooth(2.03, 3.1, t - 4.8));
    }
    private static double smooth(double start, double end, double at) {
        return AwakeningCast.smooth((at - start) / (end - start));
    }
}

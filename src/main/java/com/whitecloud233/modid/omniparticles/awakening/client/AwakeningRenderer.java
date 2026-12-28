package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningCast.*;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** The source uses one proxy per batch. Forge submits the same local-space equations from
 * one camera snapshot. Draw ranges are independent of the number of intercepted projectiles. */
final class AwakeningRenderer {
    private static final float RAD = Mth.DEG_TO_RAD;
    private static final int FIELD = 0, CORE = 2, PROJECTILES = 7, TARGETS = 8;
    private static final int FULL = 1728, MEDIUM = 864, DISTANT = 432;
    private static final Vec3 AHEAD = new Vec3(0, 0, 9.2);
    private static final float[] POINTS = new float[24 * 3];

    private AwakeningRenderer() {}

    static void release() { AwakeningPrograms.release(); }

    static void field(RenderLevelStageEvent event, AbstractClientPlayer player, AwakeningCast cast,
                      boolean first, int count) {
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = AwakeningPresentation.now(pt);
        var pose = cast.pose(now);
        var world = new Matrix4f(event.getModelViewMatrix());
        var projection = new Matrix4f(event.getProjectionMatrix());
        var camera = event.getCamera().getPosition();
        Vec3 foot = player.getPosition(pt);
        boolean own = player == Minecraft.getInstance().player;
        float visibility = first && Config.FIRST_PERSON_EFFECTS.get() == Config.OwnEffects.FADED ? .54f : 1f;
        int density = !own && (count > 2 || foot.distanceToSqr(camera) > 24 * 24) ? DISTANT
                : first && visibility < 1 || !own && count > 1 || LayoutPrefs.lowAwakeningDetail() ? MEDIUM : FULL;
        Runnable fallback = () -> {
            try (var pass = new Pass()) {
                if (cast.passive) {
                    AwakeningBody.sign(player, cast, AwakeningBody.translated(world, foot.subtract(camera)), projection, pt);
                    return;
                }
                if (first) AwakeningBody.sleeves(player, cast, pt, world, projection, camera);
                var shader = program("field_" + cast.route.id());
                if (shader != null) {
                    var arena = new Arena(shader, world, projection, camera, foot, player, cast, pose, pt, first, own, density);
                    arena.drawField(AwakeningPost.encoding() ? 1f : visibility);
                }
                pulses(world, projection, camera, cast, now, visibility);
            }
        };
        if (own && !cast.passive && AwakeningPost.enabled(player)) {
            int follow = first ? AwakeningReplay.returning() : -1;
            boolean recorded = first && !cast.rite() && program("arena") != null;
            int action = recorded && follow >= 0 ? 4 : pose.action();
            int row = recorded ? AwakeningArena.row(cast, pose, follow, now) : pose.row();
            Vec3 aim = recorded ? AwakeningArena.aim(cast, action, camera, foot) : cast.goal;
            var cue = AwakeningLighting.project(cast, action, row, foot, camera, world, projection, recorded, aim);
            Runnable geometry = !recorded ? fallback : () -> {
                if (follow < 0) AwakeningBody.sleeves(player, cast, pt, world, projection, camera);
                AwakeningArena.draw(player, cast, action, row, world, projection, camera, foot, aim, now);
                pulses(world, projection, camera, cast, now, 1f);
            };
            if (AwakeningPost.submit(player, cast, projection, visibility, cue, recorded, geometry, fallback)) return;
        }
        BodyFxFrame.world(fallback);
    }

    private static final class Arena {
        final ShaderInstance shader;
        final Matrix4f view, projection;
        final AwakeningCast cast;
        final StudyPath route;
        final Pose pose;
        final Vec3 foot, base;
        final List<Vec3> marks;
        final boolean own, first;
        final int density, cores;
        final float yaw, spin, pitch, daylight, tilt;

        Arena(ShaderInstance shader, Matrix4f world, Matrix4f projection, Vec3 eye, Vec3 foot,
              AbstractClientPlayer p, AwakeningCast cast, Pose pose, float pt, boolean first, boolean own, int density) {
            this.shader = shader;
            this.projection = projection;
            this.cast = cast;
            this.route = cast.route;
            this.pose = pose;
            this.foot = foot;
            this.first = first;
            this.own = own;
            this.density = density;
            yaw = first ? p.getViewYRot(pt) : AwakeningBody.bodyYaw(p, cast, pose, pt);
            pitch = Mth.clamp(p.getViewXRot(pt), -75, 75) * RAD;
            daylight = Minecraft.getInstance().level.getSkyDarken(pt);
            boolean locked = pose.action() == END || route == StudyPath.LAW && pose.action() == TWO;
            marks = locked ? cast.locked : cast.points;
            cores = route == StudyPath.CRAFT ? Math.min(3, Math.min(marks.size(), cast.load)) : 0;
            // The lattice is a world grid. Shifting only by an entire 12-cell period prevents swimming.
            tilt = cast.tilt(AwakeningPresentation.now(pt));
            Vec3 origin = route == StudyPath.ECHO && pose.action() == END ? cast.origin : cast.fieldAnchor(foot);
            base = route == StudyPath.LAW ? new Vec3(grid(origin.x), grid(origin.y), grid(origin.z)) : origin;
            spin = route == StudyPath.LAW ? 0 : pose.action() != IDLE ? cast.heading : yaw;
            view = AwakeningBody.translated(world, base.subtract(eye)).rotateY(-spin * RAD);
        }

        private double grid(double x) { return 13.8 * Math.rint(x / 13.8); }
        private Vec3 local(Vec3 world) { return world.subtract(base).yRot(spin * RAD); }

        private void submit(int batch, int layer, int limit, int slots, Vec3 mark, int index, Vec3 goal, int width) {
            if (slots <= 0) return;
            shader.safeGetUniform("Draw").set((float)batch, layer, Math.min(slots, limit * 6), slots);
            shader.safeGetUniform("Mark").set((float)mark.x, (float)mark.y, (float)mark.z, index);
            shader.safeGetUniform("Goal").set((float)goal.x, (float)goal.y, (float)goal.z, width);
            AwakeningPrograms.draw(shader, limit, layer == SOLID && AwakeningPost.encoding() ? TAGGED : layer);
        }

        void drawField(float visibility) {
            boolean water = route == StudyPath.ECHO && !LayoutPrefs.enabled("hide_awakening_water");
            int action = pose.action();
            float heading = -cast.fieldHeading(action == IDLE ? yaw : cast.heading) * RAD;
            matrices(shader, view, projection);
            shader.safeGetUniform("Encode").set(AwakeningPost.encoding() ? 1f : 0f);
            if (route != StudyPath.LAW && route != StudyPath.MOTION) shader.setSampler("Sampler0", sheet("rite_" + route.id()));
            shader.safeGetUniform("Frame").set((float)action, 336 + pose.row(), pose.time(), route == StudyPath.CRAFT ? cores : cast.load);
            shader.safeGetUniform("Blend").set(336f + pose.past(), pose.blend(), daylight, first ? 1f : 0f);
            shader.safeGetUniform("Field").set(water ? 1f : 0f, visibility, heading,
                    route == StudyPath.LAW ? tilt : cast.split ? 1f : 0f);
            shader.safeGetUniform("Info").set(pitch, Mth.wrapDegrees(yaw - spin) * RAD, marks.size(), own ? 1f : 0f);
            java.util.Arrays.fill(POINTS, 0f);
            for (int i = 0; i < marks.size(); i++) {
                Vec3 point = marks.get(i);
                // Echo offsets are relative to the confirmed stance. Carry the formation with interpolated
                // feet between heartbeats, but freeze the four starting places for the convergence.
                Vec3 v = route == StudyPath.ECHO && i < 4 && action != END
                        ? point.subtract(cast.anchorBase).yRot(spin * RAD) : local(point);
                POINTS[3*i] = (float)v.x;
                POINTS[3*i+1] = (float)v.y;
                POINTS[3*i+2] = (float)v.z;
            }
            shader.safeGetUniform("Points").set(POINTS);
            Vec3 goal = action == IDLE ? AHEAD : local(cast.goal);
            Vec3 mark = switch (route) {
                case LAW -> local(cast.fieldAnchor(foot));
                case CRAFT -> cores == 0 ? Vec3.ZERO : local(marks.get(cores - 1));
                case ECHO -> action == END ? local(foot) : action == TWO ? local(cast.origin) : Vec3.ZERO;
                case BIO, MOTION -> action == ONE || action == TWO ? local(cast.origin) : Vec3.ZERO;
                default -> Vec3.ZERO;
            };
            if (water || action == END && (route == StudyPath.CRAFT || route == StudyPath.BIO))
                submit(FIELD, OVERLAY, 1, 2, mark, 0, goal, 0);
            // Each authored batch has up to 10,368 quads. Use the source indices but distribute
            // the grain budget over both halves. Skip empty extra ranges on the first three routes.
            int slots = switch (route) {
                case ARMS -> action == END ? 20736 : action == ONE ? 9342 : 7776;
                case MOTION -> action == END ? 20304 : action == IDLE ? 10368 : 11718;
                case LAW -> action == END ? 18720 : 10368;
                default -> 20736;
            };
            submit(FIELD, SOLID, density, slots, mark, 0, goal, 0);
            if (route == StudyPath.CRAFT) craft(goal);
            else if (route == StudyPath.LAW && action == TWO) {
                // A later live packet contains *new* nodes, not the return destinations.
                int bolts = LayoutPrefs.lowAwakeningDetail() ? 3 : 8;
                submit(PROJECTILES, SOLID, 320, Math.min(bolts, marks.size() / 2) * 240, mark, 0, goal, 0);
            } else if (!cast.quiet) {
                int firstTarget = route == StudyPath.ECHO ? 4 : 0;
                int limit = LayoutPrefs.lowAwakeningDetail() ? 4 : 8;
                int n = Math.min(route == StudyPath.LAW && action == IDLE ? 3 * limit : limit, marks.size() - firstTarget);
                int stride = switch (route) {
                    case LAW -> action == END ? 1056 : 99;
                    case MOTION -> 828;
                    case ARMS -> 2274;
                    default -> 2052;
                };
                submit(TARGETS, SOLID, density == DISTANT ? 144 : DISTANT, n * stride,
                        Vec3.ZERO, firstTarget, goal, stride);
            }
            submit(FIELD, GLOW, 96, 576, mark, 0, goal, 0);
        }

        private void craft(Vec3 goal) {
            if (pose.action() != END || pose.row() < 308) {
                // The newest core already lives in the main field. Close the last edge without
                // submitting another gimbal, just as in awakening_rite.py.
                for (int i = 0; i < cores - 1; i++)
                    submit(CORE, SOLID, density == DISTANT ? 144 : DISTANT, 4056,
                            local(marks.get(i)), 0, local(marks.get(i + 1)), 0);
                if (cores == 3) submit(CORE, SOLID, 144, 1200, local(marks.get(2)), -1, local(marks.get(0)), 0);
            }
            submit(PROJECTILES, SOLID, 256, (marks.size() - cores) * 64, Vec3.ZERO, cores, goal, 0);
        }
    }

    private static void pulses(Matrix4f view, Matrix4f projection, Vec3 camera, AwakeningCast actor,
                               double now, float alpha) {
        var shader = program("pulse");
        if (shader == null) return;
        actor.strokes.draw(now, LayoutPrefs.lowAwakeningDetail() ? 3 : 14, stroke -> {
            var origin = stroke.from();
            var delta = stroke.to().subtract(origin);
            matrices(shader, AwakeningBody.translated(view, origin.subtract(camera)), projection);
            shader.safeGetUniform("Pulse").set((float)actor.route.ordinal(), (float)stroke.age(now),
                    (float)stroke.mode(), stroke.power());
            shader.safeGetUniform("Goal").set((float)delta.x, (float)delta.y, (float)delta.z, alpha);
            AwakeningPrograms.draw(shader, 16, GLOW);
        });
    }
}

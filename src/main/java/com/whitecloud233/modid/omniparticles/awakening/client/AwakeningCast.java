package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.Cue;
import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.Phase;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One visible caster. Heartbeats, pose changes, shots and late contacts have independent clocks. */
final class AwakeningCast {
    static final int IDLE = 0, ONE = 1, TWO = 2, END = 3;
    static final int FADE_TICKS = 10;
    final StudyPath route;
    final int entity;
    final boolean passive;
    long start;
    long stamp, refreshed, changed, lastSound = -100, ending = -1;
    int action, past, load, hand = -1;
    boolean split, quiet;
    float heading;
    Vec3 origin, goal, anchorBase;
    List<Vec3> points = List.of(), locked = List.of();
    final AwakeningStrokes strokes = new AwakeningStrokes();
    private long punch = -100;
    private long tiltStart = -100;
    private int tiltSide;
    private float tiltHeading;
    private Vec3 tiltAnchor;
    record Pose(int action, int row, int past, float blend, float age, float time, float amount, float swing) {}

    AwakeningCast(Cue cue, long now, float yaw) {
        route = cue.route();
        entity = cue.entity();
        passive = cue.phase() == Phase.PASSIVE;
        start = changed = refreshed = now;
        stamp = cue.tick();
        heading = yaw;
        origin = cue.origin();
        goal = cue.goal();
    }

    void update(Cue cue, long now, float yaw) {
        stamp = cue.tick();
        if (cue.phase() == Phase.CANCEL) {
            if (ending < 0) ending = now;
            strokes.clear();
            tiltSide = 0;
            return;
        }
        int side = cue.impact().hand();
        int stroke = side != 0 ? side : cue.phase() == Phase.BASIC ? -hand : hand;
        strokes.accept(cue, now, stroke);
        if (cue.phase() == Phase.STRIKE) {
            if (route == StudyPath.ARMS && action == END && now - punch >= 2) swing(now, stroke);
            return;
        }
        refreshed = now;
        if (cue.phase() == Phase.PASSIVE) return;
        if (cue.phase() == Phase.BASIC) {
            swing(now, stroke);
            List<Vec3> anchors = cue.points().isEmpty() ? points : cue.points();
            if (route == StudyPath.ECHO || route == StudyPath.CRAFT) {
                points = anchors;
                if (route == StudyPath.ECHO && anchors.size() >= 4)
                    anchorBase = new Vec3(cue.origin().x, anchors.get(0).y, cue.origin().z);
            }
            load = cue.load();
            return;
        }
        load = cue.load();
        split = cue.split();
        points = cue.points();
        anchorBase = cue.phase() == Phase.PRIMARY && route == StudyPath.ECHO ? cue.goal() : cue.origin();
        if (cue.phase() == Phase.LIVE || cue.phase() == Phase.BEGIN) return;
        int next = sequence(cue);
        quiet = route == StudyPath.ARMS && cue.phase() == Phase.PRIMARY;
        past = row(now);
        changed = now;
        action = next;
        locked = points;
        origin = cue.origin();
        goal = cue.goal();
        Vec3 direction = goal.subtract(origin);
        heading = direction.horizontalDistanceSqr() < .01 || route == StudyPath.ECHO ? yaw
                : (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
        if (route == StudyPath.LAW && cue.phase() == Phase.PRIMARY) {
            tiltSide = side;
            tiltHeading = heading = Mth.wrapDegrees(heading - 90f * side);
            tiltStart = now;
            tiltAnchor = origin;
        } else if (next == END) tiltSide = 0;
        if (quiet) swing(now, stroke);
    }

    // H and J describe keys. Sequence numbers refer to the two takes on each route's pose sheet.
    static int sequence(Cue cue) {
        if (cue.phase() == Phase.FINISH) return END;
        boolean j = cue.phase() == Phase.SECONDARY;
        return switch (cue.route()) {
            case ARMS -> j && cue.impact().lines().isEmpty() ? ONE : TWO;
            case MOTION -> ONE;
            case LAW -> j ? TWO : ONE;
            case CRAFT, BIO, ECHO -> j ? ONE : TWO;
        };
    }

    private void swing(long now, int side) {
        hand = side;
        punch = now;
    }

    Vec3 fieldAnchor(Vec3 foot) { return tiltSide != 0 ? tiltAnchor : foot; }
    float fieldHeading(float yaw) { return tiltSide != 0 ? tiltHeading : yaw; }

    int tiltDirection() { return tiltSide == 0 ? 1 : tiltSide; }
    float tilt(double now) { return tiltSide * tiltAt((now - tiltStart) / 20.); }

    static float tiltAt(double age) {
        double t = Mth.clamp(age / .35, 0., 1.) - 1;
        double rise = 1 + 2.70158 * t * t * t + 1.70158 * t * t;
        double u = Mth.clamp((age - 1.5) / .5, 0., 1.);
        double fall = u < .5 ? 4 * u * u * u : 1 - 4 * Math.pow(1 - u, 3);
        return (float)Math.toRadians(20 * (rise - fall));
    }

    void tick(long now) {
        if (now - tiltStart >= 40) tiltSide = 0;
        if (passive || ending >= 0) return;
        int duration = switch (action) {
            case ONE -> 28;
            case TWO -> 38;
            case END -> rite() ? 42 : 30;
            default -> 0;
        };
        if (duration > 0 && now - changed >= duration) {
            past = row(now);
            action = IDLE;
            quiet = false;
            locked = List.of();
            changed = now;
        }
    }

    boolean expired(long now) {
        if (ending >= 0) return now >= ending + FADE_TICKS;
        return now - refreshed > (passive ? 32 : action == END ? 48 : 30);
    }

    boolean rite() { return route == StudyPath.CRAFT || route == StudyPath.BIO || route == StudyPath.ECHO; }

    void returned(long now) {
        if (action == IDLE && ending < 0) start = changed = now;
    }

    // Keep the 20 Hz clock in ticks. At 6 ticks a round-trip through .3 seconds can land on row 341.
    // Only the recorded camera samples between the tripled windup frames. Both paths then run at 60 Hz.
    int finishRow(double now, boolean recorded) {
        double frames = Math.max(0., (ending >= 0 ? ending : now) - changed) * 3;
        if (!rite()) {
            if (!recorded) frames = Math.floor(frames);
            frames += 2 * Math.min(18., frames);
        }
        return Math.min(AwakeningScore.RETURN - 1, 288 + (int) frames);
    }

    private int row(double now) {
        if (action == END) return finishRow(now, false);
        int frame = Math.max(0, (int)((now - changed) * 3));
        if (action == ONE) return 90 + Math.min(83, frame);
        if (action == TWO) return 174 + Math.min(113, frame);
        int live = (int)Math.max(0, (now - start) * 3);
        return live < 84 ? live : 62 + Math.abs((live - 84) % 44 - 22);
    }

    Pose pose(double now) {
        double at = ending >= 0 ? ending : now;
        float age = (float)((at - changed) / 20.), seconds = (float)((now - start) / 20.);
        float blend = smooth(age / (action == IDLE ? .35 : .18));
        float amount = smooth(seconds / .45) * (ending < 0 ? 1 : 1 - smooth((now - ending) / FADE_TICKS));
        float extension = hand * smooth(Math.min(now - punch, (5. - (now - punch)) / 2.7));
        if (action == END) seconds -= Mth.clamp(age - (rite() ? .9f : .3f), 0, .25f);
        return new Pose(action, row(at), past, blend, age, seconds, amount, extension * amount);
    }

    /** Render-only interpolation of instantaneous server moves. Never write player or camera state. */
    Vec3 travel(Pose pose, Vec3 foot, boolean local) {
        double t = pose.age;
        if (route == StudyPath.ECHO && action == END) {
            if (local) return foot;
            return origin.lerp(goal, smooth((t - .58) / .31)).lerp(foot, smooth((t - .90) / .25));
        }
        double left = 0;
        if (action == ONE && route == StudyPath.MOTION && t < .33)
            left = Math.pow(2, -10 * Math.max(0, (t - .08) / .25));
        if (action == TWO) left = switch (route) {
            case BIO -> 1 - smooth((t - .02) / .60);
            case ECHO -> 1 - smooth((t - .095) / .105);
            default -> 0;
        };
        if (left <= 0) return foot;
        double distance = origin.distanceTo(foot);
        return foot.lerp(origin, left * (local ? Math.min(1., 1.2 / Math.max(.001, distance)) : 1.))
                .lerp(foot, 1 - pose.amount);
    }

    static float smooth(double x) {
        float k = (float)Mth.clamp(x, 0., 1.);
        return k * k * (3 - 2 * k);
    }
}

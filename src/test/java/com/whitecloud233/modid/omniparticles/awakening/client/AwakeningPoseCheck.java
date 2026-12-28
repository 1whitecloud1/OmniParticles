package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.*;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** Plays server cues on the client timeline with no window or graphics context. */
public final class AwakeningPoseCheck {
    private static final Vec3 GOAL = new Vec3(-5.55, 0, 0);
    private static final Impact EMPTY = new Impact(false, false, 0, List.of(), List.of(), List.of());
    private static int checks;

    private static Cue cue(StudyPath path, Phase phase, Impact impact) {
        return new Cue(null, new UUID(1, 2), 3, 5, path, phase, Vec3.ZERO, GOAL, List.of(), 0, false, impact);
    }
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Awakening pose check " + (checks + 1));
        checks++;
    }
    private static void actions(StudyPath path, int h, int j) {
        check(AwakeningCast.sequence(cue(path, Phase.PRIMARY, EMPTY)) == h);
        check(AwakeningCast.sequence(cue(path, Phase.SECONDARY, EMPTY)) == j);
        check(AwakeningCast.sequence(cue(path, Phase.FINISH, EMPTY)) == AwakeningCast.END);
    }

    private static void finish(StudyPath path, int windup, int duration) {
        var begin = cue(path, Phase.BEGIN, EMPTY);
        var actor = new AwakeningCast(begin, 20, 0);
        actor.update(cue(path, Phase.FINISH, EMPTY), 35, 0);
        int hit = 35 + windup;
        check(actor.pose(hit - .001).row() < 342);
        for (int tick = hit; tick <= hit + 5; tick++) {
            var pose = actor.pose(tick);
            check(pose.row() == 342 + 3 * (tick - hit));
            check(Math.abs(pose.time() - actor.pose(hit).time()) < .00001);
            if (windup == 6) check(AwakeningArena.row(actor, pose, -1, tick) == pose.row());
        }
        for (int i = 0; i < 15; i++) {
            double time = hit + (i + .5) / 3.;
            var pose = actor.pose(time);
            check(pose.row() == 342 + i);
            if (windup == 6) check(AwakeningArena.row(actor, pose, -1, time) == pose.row());
        }
        check(actor.pose(hit + 5.5).time() > actor.pose(hit).time());
        actor.tick(35 + duration - 1);
        check(actor.action == AwakeningCast.END);
        actor.tick(35 + duration);
        check(actor.action == AwakeningCast.IDLE);
    }

    public static void main(String[] args) {
        for (var path : List.of(StudyPath.ARMS, StudyPath.MOTION, StudyPath.LAW)) finish(path, 6, 30);
        for (var path : List.of(StudyPath.CRAFT, StudyPath.BIO, StudyPath.ECHO)) finish(path, 18, 42);
        actions(StudyPath.ARMS, 2, 1);
        actions(StudyPath.MOTION, 1, 1);
        actions(StudyPath.LAW, 1, 2);
        actions(StudyPath.CRAFT, 2, 1);
        actions(StudyPath.BIO, 2, 1);
        actions(StudyPath.ECHO, 2, 1);
        var tilt = new Impact(false, false, 1, List.of(), List.of(), List.of());
        var tip = cue(StudyPath.LAW, Phase.PRIMARY, tilt);
        var actor = new AwakeningCast(tip, 0, 0);
        actor.update(tip, 1, 0);
        check(Math.abs(actor.heading) < .001 && Math.abs(actor.tilt(8) - Math.toRadians(20)) < .001);
        check(actor.fieldAnchor(GOAL).equals(Vec3.ZERO));
        actor.update(cue(StudyPath.LAW, Phase.LIVE, EMPTY), 9, 90);
        check(actor.heading == 0 && actor.changed == 1);
        var hit = new Impact(true, false, -1, List.of(GOAL), List.of(Vec3.ZERO, GOAL),
                List.of(new Trace(Vec3.ZERO, GOAL, 30)));
        check(AwakeningCast.sequence(cue(StudyPath.ARMS, Phase.SECONDARY, hit)) == 2);
        actor.update(cue(StudyPath.LAW, Phase.STRIKE, hit), 10, 120);
        var strokes = new ArrayList<AwakeningStrokes.Stroke>();
        actor.strokes.draw(11, 14, strokes::add);
        check(strokes.size() == 3 && strokes.get(0).power() < -1 && actor.changed == 1 && actor.heading == 0);
        strokes.clear();
        actor.strokes.draw(11, 1, strokes::add);
        check(strokes.size() == 1 && strokes.get(0).mode() == AwakeningStrokes.SPARK);
        strokes.clear();
        actor.strokes.draw(20, 14, strokes::add);
        check(strokes.size() == 1 && strokes.get(0).mode() == AwakeningStrokes.TRACE);
        actor.tick(41);
        check(actor.tilt(41) == 0 && actor.fieldAnchor(GOAL).equals(GOAL));
        actor.update(cue(StudyPath.LAW, Phase.CANCEL, EMPTY), 42, 0);
        strokes.clear();
        actor.strokes.draw(42, 14, strokes::add);
        check(strokes.isEmpty() && actor.expired(52));
        System.out.println("AwakeningPoseCheck OK: " + checks + " checks");
    }
}

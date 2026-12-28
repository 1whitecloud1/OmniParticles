package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Observes committed bodies and server movement. The form controllers still own roll and grip. */
public final class MotionStudies {
    private static final Map<ServerPlayer, Session> LIVE = new WeakHashMap<>();

    private static final class Session {
        final MotionRoute route = new MotionRoute();
        final MotionGrip grip = new MotionGrip();
        Vec3 last;
        long tick, turnUntil;
        boolean starting;
    }

    private MotionStudies() {}

    private static Session session(ServerPlayer p) {
        return LIVE.computeIfAbsent(p, ignored -> new Session());
    }

    public static void clear(ServerPlayer p) { LIVE.remove(p); }

    public static void changed(MorphSessions.Change change) {
        ServerPlayer p = change.player();
        String next = change.after().form();
        if (BaseForm.byId(next) == null) { clear(p); return; }
        if (next.equals(change.before().form()) || !StudyProgress.active(p)) return;
        // The charged cube release writes its roll after the transition callback. Apply once at END.
        Session s = session(p);
        s.starting = next.equals("ball") && StudySamples.pending(p, "motion") != null;
        s.turnUntil = 0;
    }

    public static boolean command(ServerPlayer p, String[] words) {
        if (words.length == 0 || !words[0].equals("act")) return false;
        String path = words.length > 1 ? words[1] : StudyProgress.main(p);
        if (!"motion".equals(path)) return false;
        if (words.length > 2) StudyMessages.tell(p, "motion.usage");
        else if (!StudyProgress.has(p, "motion", 2)) StudyMessages.tell(p, "motion.rank");
        else if (!StudySpace.micro(p) || !MotionSpace.mobile(p)) StudyMessages.tell(p, "body");
        else act(p, session(p));
        return true;
    }

    private static void act(ServerPlayer p, Session s) {
        var state = MorphSessions.current(p);
        long now = p.level().getGameTime();
        boolean paper = state.form().equals("paper");
        if (state.form().equals("ball") && StudySamples.pending(p, "motion") != null) {
            s.starting = false;
            start(p, s);
            return;
        }
        if (paper && s.grip.available(now)) {
            if (state.style().equals("wall")) StudyMessages.tell(p, "motion.attached");
            else if (Forms.studyGrip(p)) {
                wall(p, s, now);
                s.grip.consume();
            } else StudyMessages.tell(p, "motion.touch");
            return;
        }
        Vec3 point = StudyMarkers.nearest(p);
        if ((!paper && !state.form().equals("ball")) || point == null || !StudyMarkers.wounds(p).contains(point)) {
            StudyMessages.tell(p, "motion.relay");
            return;
        }
        int wait = Tuning.ticks(p, "study_move", 16);
        boolean demo = StudyProgress.demo(p);
        if (wait < 0 || StudyFunding.remaining(p, "move", demo) > 0) {
            StudyMessages.tell(p, wait < 0 ? "motion.disabled" : "motion.cooldown");
            return;
        }
        Vec3 aim = MotionSpace.flat(point.subtract(p.position()));
        if (aim == Vec3.ZERO || !MotionSpace.push(p, aim.scale(.55).add(0, paper ? .24 : 0, 0))) {
            StudyMessages.tell(p, "motion.blocked");
            return;
        }
        StudyFunding.start(p, "move", wait, demo);
    }

    private static void start(ServerPlayer p, Session s) {
        var sample = StudySamples.pending(p, "motion");
        if (sample == null) return;
        Vec3 tangent = MotionSpace.tangent(sample.direction(), p.getLookAngle());
        if (tangent == Vec3.ZERO) { StudyMessages.tell(p, "motion.aim"); return; }
        boolean used = StudySamples.use(p, "motion", data -> {
            if (!MotionSpace.swept(p, tangent.scale(.8))) return false;
            if (data.training()) return true;
            if (!Forms.studyRoll(p, tangent)) return false;
            s.turnUntil = data.amount() == 3 ? data.until() : 0;
            return true;
        });
        if (!used) StudyMessages.tell(p, "motion.retry");
        else if (sample.training()) StudyMessages.tell(p, "motion.training");
    }

    /** Called only by the real ball collision response; the first bounce spends the turn. */
    public static Vec3 bounced(ServerPlayer p, Vec3 roll, double speed) {
        Session s = LIVE.get(p);
        if (s == null || s.turnUntil == 0) return roll;
        long until = s.turnUntil;
        s.turnUntil = 0;
        if (p.level().getGameTime() >= until || !StudyProgress.has(p, "motion", 4)
                || !MorphSessions.current(p).form().equals("ball") || !MotionSpace.mobile(p)) return roll;
        Vec3 aim = MotionSpace.flat(p.getLookAngle());
        return aim != Vec3.ZERO && MotionSpace.swept(p, aim.scale(Math.min(1, speed))) ? aim : roll;
    }

    private static void wall(ServerPlayer p, Session s, long now) {
        var face = MotionSpace.wall(p);
        if (face == null) return;
        boolean stable = "paper".equals(MorphSessions.current(p).form()) || Math.abs(p.getDeltaMovement().y) < .18;
        if (s.grip.contact(face, p.position(), stable, now)) StudyFacts.record(p, "second_wall");
    }

    public static void tick(ServerPlayer p) {
        var body = MorphSessions.current(p);
        if (!StudyProgress.active(p) || BaseForm.byId(body.form()) == null) { clear(p); return; }
        long now = p.level().getGameTime();
        Vec3 at = p.position();
        Session s = session(p);
        if (!MotionSpace.mobile(p) || s.last != null && (s.last.distanceToSqr(at) > 36 || now - s.tick > 4)) {
            clear(p);
            StudyFacts.reset(p, "motion");
            return;
        }
        s.last = at;
        s.tick = now;
        if (s.starting) {
            s.starting = false;
            if (body.form().equals("ball")) start(p, s);
            body = MorphSessions.current(p);
        }
        String form = body.form();
        String style = body.style();
        boolean climb = form.equals("ribbon") && style.equals("climb");
        boolean glide = form.equals("paper") && style.equals("glide") && !p.onGround();
        boolean rolling = form.equals("ball") && (style.equals("rolling") || style.equals("laden"));
        boolean tunnel = form.equals("cube") && MotionSpace.tunnel(p);
        MotionRoute route = s.route;
        if (route.expire(now)) StudyFacts.reset(p, "motion");
        String leg = route.observe(tunnel ? "cube" : glide ? "paper" : climb ? "ribbon" : "", at, now,
                StudyProgress.has(p, "motion", 4));
        if (leg != null) {
            StudyFacts.record(p, leg);
            if (tunnel && StudyProgress.has(p, "motion", 1))
                StudyMessages.tell(p, MotionSpace.ballFits(p) ? "motion.clear" : "motion.tight");
            if ((glide || climb) && StudyProgress.has(p, "motion", 2)) s.grip.offer(now);
        }
        if (StudyProgress.has(p, "motion", 2) && (climb || form.equals("paper") && style.equals("wall"))) wall(p, s, now);
        if (route.roll(rolling, at, now, !rolling && route.rolling() && MotionSpace.grounded(p))) {
            StudyFacts.record(p, "roll_stop");
            if (route.next() != null) StudyMessages.tell(p, "motion.return");
        }
        Vec3 goal = route.next();
        if (goal != null) {
            if (route.visit(at, route.remaining() == 1 && MotionSpace.grounded(p))) StudyFacts.record(p, "retraced");
            else if (now % 5 == 0) p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, false,
                    goal.x, goal.y + .25, goal.z, 5, .16, .16, .16, .01);
        }
        if (StudyProgress.has(p, "motion", 3) && StudyProgress.rank(p, "motion") == 3) {
            String trail = route.trail(StudyMarkers.points(p), form, at);
            if (trail != null) StudyFacts.record(p, trail);
        }
    }
}

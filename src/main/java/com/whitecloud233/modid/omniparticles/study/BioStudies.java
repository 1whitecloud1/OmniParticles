package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.mimic.MimicForms;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Server entry points for animal observation, learned organs and the three-terrain relay. */
public final class BioStudies {
    private static final Map<ServerPlayer, Session> LIVE = new WeakHashMap<>();

    private static final class Session {
        final BioObservation observation = new BioObservation();
        final BioOrgans organs = new BioOrgans();
        BioCourse course;
        Vec3 last;
        long tick, hitUntil;
        String hit = "impact";

        void interrupt(ServerPlayer p) {
            if (course != null) StudyFacts.reset(p, "bio");
            course = null;
        }
    }

    private BioStudies() {}

    private static Session session(ServerPlayer p) {
        return LIVE.computeIfAbsent(p, ignored -> new Session());
    }

    public static int equipped(ServerPlayer p) {
        return TraitBook.equipped(p).size();
    }

    public static void sample(ServerPlayer p, LivingEntity actor) {
        if (StudyProgress.active(p) && actor != null) session(p).observation.sample(p, actor);
    }

    public static void wounded(ServerPlayer p, LivingEntity actor) {
        Session s = LIVE.get(p);
        if (s == null || !BioObservation.common(actor)) return;
        s.observation.wounded(actor);
        s.interrupt(p);
    }

    public static boolean keepSwimming(ServerPlayer p) {
        Session s = LIVE.get(p);
        if (s == null || !human(p) || !StudyProgress.active(p)) return false;
        long now = p.level().getGameTime();
        return s.organs.swimming(now) || s.course != null && s.course.practicing(now);
    }

    public static void leaveMicro(ServerPlayer p) {
        Session s = LIVE.get(p);
        if (s != null) {
            s.organs.cancel();
            s.interrupt(p);
        }
    }

    public static void clear(ServerPlayer p) {
        Session s = LIVE.remove(p);
        if (s != null) s.interrupt(p);
    }

    private static boolean human(ServerPlayer p) {
        return "human".equals(MorphSessions.current(p).form());
    }

    public static boolean command(ServerPlayer p, String[] words) {
        if (words.length == 0) return false;
        String key = words[0];
        int n = words.length;
        boolean act = key.equals("act") && (n == 1 ? "bio".equals(StudyProgress.main(p)) : "bio".equals(words[1]));
        if (!act && !key.equals("gene") && !key.equals("trait") && !key.equals("ready")
                && !key.equals("course") && !key.equals("recoil")) return false;
        if (!StudyProgress.active(p) || !StudySpace.micro(p)) {
            StudyMessages.tell(p, "body");
            return true;
        }
        Session s = session(p);
        if (key.equals("gene") && (n == 2 || n == 3)) {
            if (TraitBook.equip(p, words)) s.organs.cancel();
        } else if (key.equals("recoil") && n == 1) {
            recoil(p, s);
        } else if (key.equals("course") && n == 2 && words[1].equals("off")) {
            s.interrupt(p);
            StudyMessages.tell(p, "bio.course.off");
        } else if (key.equals("course") && n == 1) {
            startCourse(p, s);
        } else if (act && n <= 2 || key.equals("trait") && n == 2 || key.equals("ready") && n == 2 && words[1].equals("glide")) {
            if (!human(p) || !MotionSpace.mobile(p)) StudyMessages.tell(p, "bio.human");
            else if (key.equals("ready")) s.organs.prepare(p);
            else s.organs.activate(p, act ? null : words[1]);
        } else StudyMessages.tell(p, "bio.usage");
        return true;
    }

    private static void recoil(ServerPlayer p, Session s) {
        if (!StudyProgress.has(p, "bio", 2)) StudyMessages.tell(p, "bio.rank");
        else if (StudyMarkers.nearest(p) == null) StudyMessages.tell(p, "bio.marker");
        else {
            StudyFacts.record(p, "recoil");
            StudyMessages.tell(p, "bio.recoil." + (p.level().getGameTime() < s.hitUntil ? s.hit : "impact"));
        }
    }

    private static void startCourse(ServerPlayer p, Session s) {
        if (!human(p) || StudyProgress.rank(p, "bio") != 4 || !StudyProgress.has(p, "bio", 4)) {
            StudyMessages.tell(p, "bio.course.rank");
        } else if (!MotionSpace.mobile(p) || p.isInWaterOrBubble() || p.isInLava() || !MotionSpace.grounded(p)) {
            StudyMessages.tell(p, "bio.course.land");
        } else {
            s.interrupt(p);
            s.course = new BioCourse(p.position(), p.level().getGameTime(), true);
            StudyMessages.tell(p, "bio.course.start");
        }
    }

    public static void tick(ServerPlayer p) {
        if (!StudyProgress.active(p)) { clear(p); return; }
        long now = p.level().getGameTime();
        Vec3 at = p.position();
        Session s = session(p);
        if (s.last != null && (at.distanceToSqr(s.last) > 36 || now - s.tick > 4)) {
            s.interrupt(p);
            s.organs.cancel();
            s.observation.reset();
        }
        s.last = at;
        s.tick = now;
        if (p.hurtTime > 0 && p.getLastDamageSource() != null) {
            var source = p.getLastDamageSource();
            s.hit = source.is(DamageTypeTags.IS_PROJECTILE) ? "pierce" : source.is(DamageTypeTags.IS_FIRE) ? "burn" : "impact";
            s.hitUntil = now + 200;
        }
        s.observation.watch(p, now);
        boolean mobile = MotionSpace.mobile(p);
        String species = mobile && "entity".equals(MorphSessions.current(p).form()) ? MimicForms.species(p) : null;
        s.observation.mimic(p, species);
        if (!mobile || !human(p) || !StudyProgress.has(p, "bio", 2)) {
            leaveMicro(p);
            return;
        }
        s.organs.tick(p, now);
        if (StudyProgress.rank(p, "bio") != 4 || !StudyProgress.has(p, "bio", 4)) {
            s.interrupt(p);
            return;
        }
        if (s.course != null && s.course.expired(now)) s.interrupt(p);
        boolean wet = p.isInWaterOrBubble();
        boolean land = !wet && !p.isInLava() && MotionSpace.grounded(p);
        if (s.course == null) {
            if (land) s.course = new BioCourse(at, now, false);
            return;
        }
        String event = s.course.advance(at, wet, land);
        if (event == null) return;
        if (event.equals("high_goal")) s.course = null;
        StudyFacts.record(p, event);
    }
}

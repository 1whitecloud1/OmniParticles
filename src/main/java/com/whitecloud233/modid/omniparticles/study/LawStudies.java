package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.SpecialSkills;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.study.StudyParcels.Parcel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A prepared surface spends its use only on successful motion, not on a request or preview. */
final class LawStudies {
    private static final double LENGTH = 3.35;
    private static final Map<ServerPlayer, Field> FIELDS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Slide> SLIDES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Zone> ZONES = new WeakHashMap<>();
    private LawStudies() {}

    private static final class Field {
        final String mode;
        final boolean practice;
        final Vec3 aim, lock;
        final long until;
        int left;
        Vec3 previous;
        double speed;
        long landing;

        Field(String mode, boolean practice, Vec3 aim, Vec3 lock, long until, int left) {
            this.mode = mode;
            this.practice = practice;
            this.aim = aim;
            this.lock = lock;
            this.until = until;
            this.left = left;
        }
    }

    record Surface(Vec3 origin, Vec3 normal, Vec3 heading, boolean organ, boolean delay,
                   boolean practice, StudySamples.Sample sample) {
        Vec3 end() { return origin.add(0, .28, 0).add(heading.scale(LENGTH)); }
    }
    record Slide(Vec3 origin, Vec3 aim, long until) {
        boolean completed(Vec3 at) { return at.subtract(origin).dot(aim) >= 1.6; }
    }
    record Zone(Vec3 center, long until) {
        boolean safe(Vec3 point, long now) { return now < until && point.subtract(center).horizontalDistanceSqr() > 1; }
    }

    static void clear(ServerPlayer p) {
        closeSurface(p);
        if (ZONES.remove(p) != null) StudyFacts.reset(p, "law");
    }
    static void closeSurface(ServerPlayer p) { FIELDS.remove(p); SLIDES.remove(p); }

    private static boolean organ(ServerPlayer p) {
        return SpecialSkills.worn(p, "halo") || SpecialSkills.worn(p, "wings");
    }

    static boolean prepare(ServerPlayer p, String mode) {
        if (!StudyProgress.has(p, "law", 1)) { StudyMessages.tell(p, "law.rail"); return false; }
        boolean permitted = switch (mode) {
            case "paper" -> true;
            case "water" -> StudyProgress.has(p, "law", 2);
            case "delay" -> StudyProgress.has(p, "law", 3);
            case "organ" -> StudyProgress.has(p, "law", 4) && organ(p);
            default -> { StudyMessages.tell(p, "law.usage"); yield false; }
        };
        if (!permitted) {
            if (mode.equals("water") || mode.equals("delay") || mode.equals("organ")) StudyMessages.tell(p, "law.requires." + mode);
            return false;
        }
        Vec3 aim = MotionSpace.flat(p.getLookAngle());
        if (aim == Vec3.ZERO) { StudyMessages.tell(p, "craft.aim"); return false; }
        Field field = new Field(mode, StudyMarkers.practice(p), aim, null, p.level().getGameTime() + 300, 1);
        field.previous = p.position();
        FIELDS.put(p, field);
        StudyMessages.tell(p, "law.ready");
        return true;
    }

    static Vec3 tangent(Vec3 normal, Vec3 aim) {
        Vec3 side = new Vec3(-normal.z, 0, normal.x);
        return side.dot(aim) < 0 ? side.reverse() : side;
    }

    static Surface surface(ServerPlayer p) {
        Field field = FIELDS.get(p);
        var sample = StudySamples.pending(p, "law");
        if (field != null && (field.until <= p.level().getGameTime() || field.practice != StudyMarkers.practice(p))) {
            FIELDS.remove(p);
            field = null;
        }
        if (sample == null && field == null || !StudySpace.micro(p)) return null;
        if (sample == null && field.mode.equals("organ")) {
            if (!organ(p) || !StudyProgress.has(p, "law", 4)) return null;
            return new Surface(p.position(), MotionSpace.flat(p.getLookAngle()), field.aim, true, false, field.practice, null);
        }
        if (sample == null && field.mode.equals("water")) return null;
        var pose = MorphSessions.current(p);
        if (!pose.form().equals("paper") || !pose.style().equals("wall")) return null;
        var wall = MotionSpace.wall(p);
        if (wall == null) return null;
        Vec3 normal = Vec3.atLowerCornerOf(wall.getOpposite().getNormal());
        Vec3 start = p.position().add(normal.scale(.32));
        if (field != null && field.lock != null && (start.distanceToSqr(field.lock) > 2.25 || !SpecialSkills.worn(p, "halo"))) return null;
        if (sample != null && (sample.training() != StudyMarkers.practice(p)
                || sample.amount() == 3 && !SpecialSkills.worn(p, "halo"))) return null;
        Vec3 heading = tangent(normal, sample == null ? field.aim : sample.direction());
        return new Surface(start, normal, heading, false, sample == null && field.mode.equals("delay"),
                sample == null ? field.practice : sample.training(), sample);
    }

    static boolean offer(ServerPlayer p, Parcel parcel) {
        if (parcel.turned) return false;
        Surface face = surface(p);
        if (face == null || face.practice != parcel.practice()) return false;
        double reach = face.organ && SpecialSkills.worn(p, "wings") ? 2.5 : 1.7;
        Vec3 incident = parcel.pos.subtract(face.origin);
        if (incident.lengthSqr() > reach * reach || !face.organ && incident.normalize().dot(face.normal) < -.6
                || !CombatWorld.clear(p, p.getEyePosition(), parcel.pos.add(0, .125, 0))) return false;
        if (face.sample != null) return StudySamples.use(p, "law", s -> s.equals(face.sample) && send(p, parcel, face));
        return send(p, parcel, face);
    }

    private static boolean send(ServerPlayer p, Parcel parcel, Surface face) {
        if (!parcel.send(p, face.end(), null, face)) return false;
        parcel.turned = true;
        if (face.sample != null && face.sample.amount() == 3) {
            FIELDS.put(p, new Field("paper", face.practice, face.heading, face.origin, face.sample.until(), 2));
        } else if (face.sample != null || --FIELDS.get(p).left == 0) FIELDS.remove(p);
        return true;
    }

    static void arrived(ServerPlayer p, Parcel parcel, Surface face) {
        if (parcel.pos.subtract(face.origin).horizontalDistanceSqr() < 2.95 * 2.95) return;
        if (face.organ) {
            if (!safe(p, parcel.pos)) return;
            StudyMessages.tell(p, "law.arrived");
            StudyFacts.at(p, "organ_turn", face.origin);
            if (StudyProgress.rank(p, "law") == 5) ZONES.remove(p);
        } else {
            if (StudyProgress.has(p, "law", 4) && StudyProgress.rank(p, "law") == 4) {
                ZONES.put(p, new Zone(face.origin.subtract(face.heading.scale(LENGTH)), p.level().getGameTime() + 1200));
                StudyFacts.reset(p, "law");
                StudyMessages.tell(p, "law.zone");
            } else StudyMessages.tell(p, "law.arrived");
            StudyFacts.at(p, "received", face.origin);
        }
    }

    private static boolean safe(ServerPlayer p, Vec3 at) {
        var zone = ZONES.get(p);
        if (zone == null || zone.safe(at, p.level().getGameTime())) return true;
        ZONES.remove(p);
        StudyFacts.reset(p, "law");
        StudyMessages.tell(p, "law.interrupted");
        return false;
    }

    private static void fall(ServerPlayer p, Field field, long now) {
        Vec3 at = p.position();
        Vec3 step = at.subtract(field.previous);
        field.previous = at;
        if (!MotionSpace.mobile(p) || step.lengthSqr() > 36) { field.landing = 0; return; }
        // Server players can have near-zero deltaMovement while a genuine descent is visible in position samples.
        double speed = Math.max(-step.y, -p.getDeltaMovement().y);
        if (speed > .12) {
            field.speed = Math.max(speed, now < field.landing ? field.speed : 0);
            field.landing = now + 8;
        }
        if (now >= field.landing || !MorphSessions.current(p).form().equals("puddle") || !MotionSpace.grounded(p)) return;
        if (MotionSpace.push(p, field.aim.scale(Math.min(.84, field.speed * .6 + .28)))) {
            FIELDS.remove(p);
            SLIDES.put(p, new Slide(at, field.aim, now + 20));
        }
    }

    static void tick(ServerPlayer p) {
        long now = p.level().getGameTime();
        Vec3 at = p.position();
        Zone zone = ZONES.get(p);
        if (zone != null && safe(p, at) && now % 5 == 0) {
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6;
                p.serverLevel().sendParticles(p, ParticleTypes.FLAME, false, zone.center.x + Math.cos(angle),
                        zone.center.y + .12, zone.center.z + Math.sin(angle), 1, 0, 0, 0, 0);
            }
        }
        Field field = FIELDS.get(p);
        if (field != null) {
            if (now >= field.until || field.practice != StudyMarkers.practice(p) || field.lock != null && surface(p) == null) FIELDS.remove(p);
            else if (field.mode.equals("water")) fall(p, field, now);
        }
        Slide line = SLIDES.get(p);
        if (line == null) return;
        if (now >= line.until || !MorphSessions.current(p).form().equals("puddle") || !MotionSpace.mobile(p)
                || at.distanceToSqr(line.origin) > 36) SLIDES.remove(p);
        else if (line.completed(at)) {
            SLIDES.remove(p);
            StudyFacts.at(p, "slide", line.origin);
        } else if (MotionSpace.grounded(p)) {
            if (now != line.until - 20) MotionSpace.push(p, line.aim.scale(.38));
            p.serverLevel().sendParticles(ParticleTypes.SPLASH, at.x, at.y + .1, at.z, 5, .16, .03, .16, .015);
        }
    }
}

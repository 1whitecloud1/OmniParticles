package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.GrainDecoy;
import com.whitecloud233.modid.omniparticles.combat.ScoutTravel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Only a confirmed swap, not a swap request or an interrupted cast, can complete a relay. */
public final class EchoStudies {
    private record Gesture(String kind, Vec3 aim, long until) {}
    private static final class Session {
        final ArrayList<Vec3> marks = new ArrayList<>(2);
        Gesture gesture;
        UUID decoy, replayed;
        Vec3 goal, recovery, focus;
    }
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private EchoStudies() {}
    static void clear(ServerPlayer p) { SESSIONS.remove(p); }
    static int count(ServerPlayer p) {
        Session row = SESSIONS.get(p);
        return row == null ? 0 : row.marks.size();
    }
    static void mark(ServerPlayer p) {
        Vec3 point = ScoutTravel.ground(p,p.position(),.6);
        if (!StudyProgress.has(p,"echo",2) || point == null) { StudyMessages.tell(p,"echo.mark_requires"); return; }
        Session row = SESSIONS.computeIfAbsent(p,ignored -> new Session());
        if (!row.marks.isEmpty() && row.marks.get(row.marks.size()-1).distanceToSqr(point)<9) {
            StudyMessages.tell(p,"echo.distance"); return;
        }
        if (row.marks.size()==2) row.marks.remove(0);
        row.marks.add(point);
        StudyMessages.tell(p,"echo.mark",row.marks.size());
    }
    static void gesture(ServerPlayer p, String kind) {
        if (!StudyProgress.has(p,"echo",2) || !List.of("watch","point","aim","screen").contains(kind)) {
            StudyMessages.tell(p,"echo.requires"); return;
        }
        Session row = SESSIONS.computeIfAbsent(p,ignored -> new Session());
        row.gesture = new Gesture(kind,p.getLookAngle(),p.level().getGameTime()+400);
        if (row.decoy != null && p.serverLevel().getEntity(row.decoy) instanceof GrainDecoy body && body.isAlive()) {
            replay(p,row,body);
        } else StudyMessages.tell(p,"echo.queued");
    }
    public static void deployed(ServerPlayer p, GrainDecoy body) {
        if (!StudyProgress.active(p)) return;
        Session row = SESSIONS.computeIfAbsent(p,ignored -> new Session());
        row.decoy = body.getUUID();
        row.goal = row.recovery = row.focus = null;
        if (StudySamples.use(p,"echo",sample -> {
            if (!CombatWorld.clear(p,body.getEyePosition(),sample.point())) return false;
            body.gesture(sample.point(),false);
            row.replayed = row.decoy;
            row.focus = sample.point();
            if (sample.amount()==3) row.recovery = p.position();
            return true;
        })) row.gesture = null;
        else if (row.gesture != null) replay(p,row,body);
    }
    private static void replay(ServerPlayer p, Session row, GrainDecoy body) {
        Gesture gesture = row.gesture;
        row.gesture = null;
        if (gesture.until <= p.level().getGameTime() || row.decoy.equals(row.replayed)) {
            StudyMessages.tell(p,"echo.used"); return;
        }
        Vec3 start = body.getEyePosition();
        Vec3 point = switch (gesture.kind) {
            case "point" -> StudyMarkers.nearest(p);
            case "screen" -> StudyDevices.current(p).stream().filter(d -> d.sorter != null && d.pos.distanceToSqr(start)<=196
                    && d.pos.distanceToSqr(p.position())>=36).map(d -> d.pos.add(0,.4,0)).findFirst().orElse(null);
            case "aim" -> {
                Vec3 target = PracticeTarget.aimed(p);
                if (target != null) yield target;
                var enemy = CombatWorld.aimed(p,16,.95);
                yield enemy != null && CombatWorld.canHit(p,enemy,false) ? enemy.getEyePosition() : null;
            }
            default -> start.add(gesture.aim.scale(3));
        };
        if (point == null || start.distanceToSqr(point)>576 || !CombatWorld.clear(p,start,point)) {
            StudyMessages.tell(p,"echo.blocked"); return;
        }
        body.gesture(point,gesture.kind.equals("screen"));
        row.replayed = row.decoy;
        row.focus = point;
        if (gesture.kind.equals("point")) {
            row.recovery = point;
            StudyFacts.object(p,"point_return",row.decoy.toString());
        }
        if (row.marks.size()==2) for (int i=0; i<2; i++) {
            if (body.position().distanceToSqr(row.marks.get(i)) < 2.25) {
                row.goal = row.marks.get(1-i);
                StudyFacts.object(p,"gestured",row.decoy.toString());
                break;
            }
        }
        StudyMessages.tell(p,"echo.played");
    }
    public static void swapped(ServerPlayer p, Vec3 at, double previousDistance, UUID actorUuid) {
        Session row = SESSIONS.get(p);
        if (row == null || !actorUuid.equals(row.decoy) || p.position().distanceToSqr(at)>.25) return;
        if (previousDistance>=8) StudyFacts.object(p,"far_swap",actorUuid.toString());
        if (row.recovery != null && row.recovery.distanceToSqr(at)<=6.25
                && (StudyMarkers.points(p).contains(row.recovery) || StudyMarkers.wounds(p).contains(row.recovery))) {
            StudyFacts.object(p,"on_mark",actorUuid.toString());
            StudyFacts.object(p,"home",actorUuid.toString());
        }
        row.decoy = null;
        row.recovery = row.focus = row.goal = null;
    }
    static void tick(ServerPlayer p) {
        var row = SESSIONS.get(p);
        if (row == null) return;
        if (p.tickCount%10==0) for (Vec3 at : row.marks) {
            p.serverLevel().sendParticles(p,ParticleTypes.SOUL_FIRE_FLAME,false,at.x,at.y+.1,at.z,3,.12,.02,.12,0);
        }
        if (row.decoy == null) return;
        var entity = p.serverLevel().getEntity(row.decoy);
        if (!(entity instanceof GrainDecoy decoy) || !entity.isAlive()) { row.decoy = null; return; }
        if (row.focus != null && p.tickCount%4==0) {
            Vec3 point = decoy.getEyePosition().lerp(row.focus,(p.tickCount%40)/40.0);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,1,0,0,0,0);
        }
        if (row.goal != null && row.goal.distanceToSqr(p.position())<=2.25) {
            row.goal = null;
            StudyFacts.object(p,"second_mark",row.decoy.toString());
        }
    }
}

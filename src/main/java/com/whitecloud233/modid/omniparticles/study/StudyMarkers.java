package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.SpecialSkills;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Drill locations never enter the player's wound account. */
public final class StudyMarkers {
    private record Drill(long until, List<Vec3> points) {}
    private static final Map<ServerPlayer,Drill> DRILLS = new WeakHashMap<>();
    private StudyMarkers() {}

    static void clear(ServerPlayer p) { DRILLS.remove(p); }
    public static boolean practice(ServerPlayer p) { return remaining(p) > 0; }
    static int remaining(ServerPlayer p) {
        var row = DRILLS.get(p);
        return row == null ? 0 : (int)Math.max(0,row.until-p.level().getGameTime());
    }
    static void drill(ServerPlayer p, boolean on) {
        StudyOffers.cancel(p);
        StudyDevices.stopDrill(p);
        CraftStudies.clear(p);
        StudySamples.cancel(p);
        clear(p);
        if (on) DRILLS.put(p,new Drill(p.level().getGameTime()+1200,List.of()));
        else PracticeTarget.clear(p);
        StudyMessages.tell(p,on ? "drill.start" : "drill.end");
    }
    static void mark(ServerPlayer p, boolean trail) {
        if (!practice(p)) { StudyMessages.tell(p,"drill.required"); return; }
        var aim = p.getLookAngle().multiply(1,0,1).normalize();
        var points = new ArrayList<Vec3>(3);
        for (int i=1; i<=(trail ? 3 : 1); i++) {
            Vec3 at = p.position().add(aim.scale(3*i)).add(0,.09,0);
            if (aim.lengthSqr() < .5 || !StudySpace.clear(p,new AABB(at,at).inflate(.09))) {
                StudyMessages.tell(p,"drill.blocked"); return;
            }
            points.add(at);
        }
        DRILLS.put(p,new Drill(DRILLS.get(p).until,List.copyOf(points)));
        StudyMessages.tell(p,trail ? "drill.trail" : "drill.dot");
    }
    public static List<Vec3> points(ServerPlayer p) { return practice(p) ? DRILLS.get(p).points : List.of(); }
    public static List<Vec3> wounds(ServerPlayer p) { return SpecialSkills.woundPoints(p); }
    public static Vec3 nearest(ServerPlayer p) {
        Vec3 aim = p.getLookAngle(), start = p.position();
        return Stream.concat(wounds(p).stream(),points(p).stream())
                .min(Comparator.comparing((Vec3 v) -> v.subtract(start).normalize().dot(aim) < .8)
                        .thenComparingDouble(start::distanceToSqr)).orElse(null);
    }
    public static void collected(ServerPlayer p) {
        String form = MorphSessions.current(p).form();
        if (form.equals("ball") || form.equals("ribbon") || form.equals("paper")) StudyFacts.record(p,"trail_"+form);
    }
    static void tick(ServerPlayer p) {
        var row = DRILLS.get(p);
        if (row == null) return;
        if (!practice(p)) { drill(p,false); return; }
        if (p.tickCount%5 != 0) return;
        for (Vec3 at : row.points) p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,false,
                at.x,at.y,at.z,4,.11,.07,.11,.01);
    }
}

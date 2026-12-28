package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatHooks;
import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.SpecialSkills;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Private, collision-checked target. No world entity, health, drops or surplus are created. */
public final class PracticeTarget {
    private static final Map<ServerPlayer, PracticeTarget> TARGETS = new WeakHashMap<>();
    private final UUID id = UUID.randomUUID();
    private final Vec3 pos;
    private final AABB box;
    private final boolean elite, shard;
    private long born, until, last = -1, gather = -1;
    private int progress, layers;
    private boolean pile, sampled;

    private PracticeTarget(String kind, Vec3 pos, long now) {
        this.pos = pos;
        elite = kind.equals("elite");
        shard = kind.equals("shard");
        pile = shard;
        born = shard ? now - 16 : now;
        until = now + (shard ? 200 : 600);
        double w = shard ? .2 : elite ? .7 : .3;
        box = new AABB(pos.x-w,pos.y,pos.z-w,pos.x+w,pos.y+(shard?.4:elite?2.7:1.95),pos.z+w);
    }

    private static PracticeTarget get(ServerPlayer p) {
        var target = TARGETS.get(p);
        if (target != null && (target.until <= p.level().getGameTime() || p.distanceToSqr(target.pos) > 256)) {
            clear(p);
            return null;
        }
        return target;
    }
    static void clear(ServerPlayer p) { TARGETS.remove(p); }
    public static boolean present(ServerPlayer p) { return get(p) != null; }
    public static boolean live(ServerPlayer p) {
        var target = get(p);
        return target != null && !target.pile;
    }

    static void lesson(ServerPlayer p, String kind) {
        if (kind.equals("stop")) { clear(p); StudyMessages.tell(p,"lesson.closed"); return; }
        if (!(kind.equals("ordinary") || kind.equals("elite") || kind.equals("shard"))
                || !"deconstruct".equals(SpecialSkills.hudFocus(p,CombatHooks.main(p)))
                || !MorphSessions.current(p).form().equals("human")) {
            StudyMessages.tell(p,"lesson.equip"); return;
        }
        Vec3 aim = p.getLookAngle().multiply(1,0,1);
        Vec3 point = p.position().add(aim.normalize().scale(4));
        var next = new PracticeTarget(kind,point,p.level().getGameTime());
        var floor = new AABB(point.x-.15,point.y-.12,point.z-.15,point.x+.15,point.y,point.z+.15);
        if (aim.lengthSqr()<.0625 || !CombatWorld.clear(p,p.getEyePosition(),point.add(0,.6,0))
                || !StudySpace.clear(p,next.box) || !p.level().getBlockCollisions(p,floor).iterator().hasNext()) {
            StudyMessages.tell(p,"lesson.space"); return;
        }
        TARGETS.put(p,next);
        StudyMessages.tell(p,next.shard ? "lesson.shard" : "lesson.begin");
    }

    public static UUID token(ServerPlayer p) {
        var target = get(p);
        return target == null ? null : target.id;
    }
    public static Vec3 aimed(ServerPlayer p) {
        var target = get(p);
        if (target == null || target.pile) return null;
        Vec3 start = p.getEyePosition();
        Vec3 point = target.box.clip(start,start.add(p.getLookAngle().scale(12))).orElse(null);
        return point != null && CombatWorld.clear(p,start,point) ? point : null;
    }
    public static void resetBeam(ServerPlayer p) {
        var target = get(p);
        if (target != null) target.progress = 0;
    }
    public static Vec3 pulse(ServerPlayer p, long now) {
        var t = get(p);
        Vec3 point = aimed(p);
        if (t == null || point == null) {
            if (t != null) t.progress = 0;
            StudySamples.missed(p);
            return null;
        }
        if (t.last < 0) {
            t.born = now;
            if (t.elite) StudyFacts.combat(p,"break",t.id.toString(),"deconstruct",p.getLookAngle(),true);
        }
        t.last = now;
        t.until = t.elite ? t.born + 120 : now + 120;
        ArmsStudies.practice(p,"deconstruct",12);
        boolean peel = ++t.progress == 5;
        if (peel) {
            t.progress = 0;
            t.layers = Math.min(5,t.layers+1);
            StudyMessages.tell(p,"lesson.layers",t.layers);
        }
        int count = t.layers;
        StudySamples.contact(p,t.id,point,true,peel,new StudySamples.Layers(count,t.until,
                () -> get(p) == t && !t.pile && !t.sampled && t.layers == count,
                amount -> { t.layers -= amount; t.sampled = true; }));
        return point;
    }
    public static void shatter(ServerPlayer p, long now) {
        var t = get(p);
        if (t == null || t.layers <= 0 || aimed(p) == null) { StudyMessages.tell(p,"lesson.aim"); return; }
        t.born = now;
        t.until = now+240;
        t.pile = true;
        StudyMessages.tell(p,"lesson.shatter",3*t.layers);
    }

    public static void collect(ServerPlayer p, Vec3 at, double radius, boolean self) {
        var t = get(p);
        long now = p.level().getGameTime();
        if (t == null || !t.pile || t.shard != self || t.gather >= 0 || now-t.born<16 || t.pos.distanceToSqr(at)>radius*radius) return;
        t.gather = now;
        t.until = now+14;
        StudyMessages.tell(p,"lesson.collected");
    }
    static void tick(ServerPlayer p) {
        var t = get(p);
        if (t == null) return;
        String form = MorphSessions.current(p).form();
        if (form.equals("native") || !t.pile && !StudyMarkers.practice(p) && !CombatHooks.main(p).equals("deconstruct")
                && StudySamples.pending(p,StudyProgress.main(p)) == null) { clear(p); return; }
        if (t.shard || form.equals("swarm")) collect(p,p.position(),2.5,t.shard);
    }
    static void snapshot(ServerPlayer p, CompoundTag view) {
        var t = get(p);
        if (t == null) return;
        var tag = new CompoundTag();
        tag.putUUID("id",t.id);
        tag.putDouble("x",t.pos.x);tag.putDouble("y",t.pos.y);tag.putDouble("z",t.pos.z);
        tag.putBoolean("elite",t.elite);tag.putBoolean("shard",t.shard);tag.putBoolean("pile",t.pile);
        tag.putLong("born",t.born);tag.putLong("until",t.until);tag.putLong("hit",t.last);tag.putLong("gather",t.gather);
        tag.putInt("layers",t.layers);
        view.put("target",tag);
    }
}

package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import com.whitecloud233.modid.omniparticles.combat.ScoutTravel;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Structures lease real core grains and hold no item stacks. */
public final class StudyDevices {
    record Spec(int price, int duration, int loan, int limit) {}
    static final Map<String,Spec> SPECS = Map.of("screen",new Spec(72,200,48,2),
            "workshop",new Spec(576,400,144,1), "node",new Spec(576,400,144,1), "body",new Spec(1728,600,288,1));
    private static final Map<ServerPlayer,List<Device>> LIVE = new WeakHashMap<>();
    private StudyDevices() {}

    public static final class Device {
        public final String id, kind;
        public final Vec3 pos, direction;
        public final boolean practice;
        public final long until;
        public final int sample;
        public boolean paused;
        public CraftStudies.Sorter sorter;
        Device(String kind, Vec3 pos, Vec3 direction, boolean practice, long until, int sample) {
            this.id = "study:"+UUID.randomUUID();
            this.kind = kind;
            this.pos = pos;
            this.direction = direction;
            this.practice = practice;
            this.until = until;
            this.sample = sample;
        }
        boolean relay() { return kind.equals("node") || kind.equals("body"); }
    }
    record Plan(Device device, String replace, String filter, StudySamples.Sample sample) {
        boolean agrees(Plan other) {
            return replace.equals(other.replace) && filter.equals(other.filter) && java.util.Objects.equals(sample,other.sample)
                    && device.practice == other.device.practice && device.kind.equals(other.device.kind);
        }
    }

    public static List<Device> current(ServerPlayer p) {
        var rows = LIVE.get(p);
        if (rows == null) return List.of();
        long now = p.level().getGameTime();
        return rows.stream().filter(d -> now < d.until && (!d.practice || StudyMarkers.practice(p))).toList();
    }
    static Plan plan(ServerPlayer p, String kind, Plan previous) {
        Spec spec = SPECS.get(kind);
        boolean practice = StudyMarkers.practice(p);
        if (spec == null || practice && !(kind.equals("screen") || kind.equals("node"))) {
            StudyMessages.tell(p,"device.practice"); return null;
        }
        var sample = kind.equals("screen") ? StudySamples.pending(p,"craft") : null;
        Vec3 at = previous == null ? p.position() : previous.device.pos;
        Vec3 direction = previous == null ? p.getLookAngle().multiply(1,0,1).normalize() : previous.device.direction;
        var device = new Device(kind,at,direction,practice,p.level().getGameTime()+spec.duration,sample==null ? 0 : sample.amount());
        if (device.relay() && (!StudyProgress.has(p,"echo",kind.equals("body")?5:4)
                || !Growth.known(p,"decoy") || Mobility.hasDecoy(p))) {
            StudyMessages.tell(p,"device.relay"); return null;
        }
        double w = device.relay() ? .3 : kind.equals("screen") ? .225 : .325;
        AABB bounds = new AABB(at.x-w,at.y,at.z-w,at.x+w,at.y+(device.relay()?1.8:1),at.z+w);
        if (p.position().distanceToSqr(at)>1 || direction.lengthSqr()<.1 || !StudySpace.clear(p,bounds)
                || !CombatWorld.clear(p,p.getEyePosition(),at.add(0,.2,0)) || device.relay() && ScoutTravel.ground(p,at,24)==null) {
            StudyMessages.tell(p,"device.blocked"); return null;
        }
        if (MorphResources.available(p)<spec.loan) { StudyMessages.tell(p,"device.grains",spec.loan); return null; }
        if (!device.relay() && !CraftStudies.prepare(p,device)) return null;
        var same = current(p).stream().filter(d -> d.kind.equals("screen")==kind.equals("screen")).toList();
        String replace = same.size() >= spec.limit ? same.get(0).id : "";
        return new Plan(device,replace,device.relay() ? "" : CraftStudies.filter(p),sample);
    }
    static boolean deploy(ServerPlayer p, Plan plan, StudyFunding.Bill bill) {
        if (plan.sample != null) return StudySamples.use(p,"craft",sample -> sample.equals(plan.sample) && commit(p,plan,bill));
        return commit(p,plan,bill);
    }
    private static boolean commit(ServerPlayer p, Plan plan, StudyFunding.Bill bill) {
        Device next = plan.device;
        if (!MorphResources.borrow(p,next.id,SPECS.get(next.kind).loan)) return false;
        if (!StudyFunding.pay(p,bill)) { MorphResources.release(p,next.id); return false; }
        if (!plan.replace.isEmpty()) remove(p,plan.replace);
        LIVE.computeIfAbsent(p,ignored -> new ArrayList<>(3)).add(next);
        if (next.relay()) StudyFacts.object(p,"relay_node",next.id);
        else CraftStudies.deployed(p,next);
        return true;
    }
    private static void remove(ServerPlayer p, String id) {
        var rows = LIVE.get(p);
        if (rows == null || !rows.removeIf(d -> d.id.equals(id))) return;
        MorphResources.release(p,id);
        if (rows.isEmpty()) LIVE.remove(p);
    }
    static void recall(ServerPlayer p, String kind) {
        for (Device d : current(p)) if (kind.isEmpty() || d.kind.equals(kind)) {
            remove(p,d.id);
            if (d.kind.equals("screen")) StudyFacts.object(p,"recalled",d.id);
        }
        StudyMessages.tell(p,"device.recalled");
    }
    static void clear(ServerPlayer p) {
        var rows = LIVE.remove(p);
        if (rows != null) rows.forEach(d -> MorphResources.release(p,d.id));
    }
    static void stopDrill(ServerPlayer p) {
        for (Device d : List.copyOf(LIVE.getOrDefault(p,List.of()))) if (d.practice) remove(p,d.id);
    }
    static void tick(ServerPlayer p) {
        var rows = LIVE.get(p);
        if (rows == null) return;
        long now = p.level().getGameTime();
        for (Device d : List.copyOf(rows)) {
            if (now >= d.until || d.pos.distanceToSqr(p.position()) > 48*48 || d.practice && !StudyMarkers.practice(p)
                    || !p.level().hasChunkAt(BlockPos.containing(d.pos))) remove(p,d.id);
        }
    }
    static void migrate(ServerPlayer p) {
        var node = current(p).stream().filter(Device::relay).findFirst().orElse(null);
        if (node == null || !StudyProgress.has(p,"echo",4)) { StudyMessages.tell(p,"device.relay"); return; }
        int delay = Tuning.ticks(p,"study_relay",300);
        boolean demo = StudyProgress.demo(p);
        int left = StudyFunding.remaining(p,"relay",demo);
        if (delay<0) { StudyMessages.tell(p,"disabled"); return; }
        if (left>0) { StudyMessages.tell(p,"cooldown",(left+19)/20); return; }
        Vec3 goal = ScoutTravel.ground(p,node.pos,24);
        if (goal == null || goal.distanceToSqr(node.pos)>.16 || p.position().distanceToSqr(goal)<4) {
            StudyMessages.tell(p,"relay.distance"); return;
        }
        if (!demo && !MorphResources.spend(p,25)) { StudyMessages.tell(p,"mass",25-MorphResources.mass(p)); return; }
        p.connection.teleport(goal.x,goal.y,goal.z,p.getYRot(),p.getXRot());
        if (p.position().distanceToSqr(goal)>.16) {
            if (!demo) MorphResources.refund(p,25);
            StudyMessages.tell(p,"device.blocked"); return;
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        StudyFunding.start(p,"relay",delay,demo);
        StudyFacts.object(p,"migrated",node.id);
        remove(p,node.id);
        StudyFacts.object(p,"reclaimed",node.id);
        StudyMessages.tell(p,"relay.done");
    }
}

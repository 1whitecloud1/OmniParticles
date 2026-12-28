package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.combat.CombatWorld;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.study.CraftStudies.Sorter;
import com.whitecloud233.modid.omniparticles.study.StudyDevices.Device;
import com.whitecloud233.modid.omniparticles.study.StudyParcels.Parcel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Attached paper and independent devices share the same two verified exits. */
final class StudySorting {
    private static final Map<ServerPlayer, Device> BODY = new WeakHashMap<>();
    private StudySorting() {}

    static void clear(ServerPlayer p) { BODY.remove(p); }

    private static Vec3 side(Vec3 v) { return new Vec3(-v.z, 0, v.x); }

    static Sorter outlets(String filter, Vec3 position, Vec3 direction, int amount) {
        Vec3 aim = MotionSpace.flat(direction);
        if (aim.lengthSqr() < .5 || amount != 0 && amount != 1 && amount != 3) return null;
        Vec3 axis = amount == 0 ? side(aim) : aim;
        Vec3 other = amount == 1 ? side(axis) : axis.reverse();
        Vec3 start = position.add(0, .3, 0);
        return new Sorter(filter, start.add(axis.scale(2)), start.add(other.scale(2)));
    }

    static boolean prepare(ServerPlayer p, Device device) {
        if (!StudySpace.micro(p) || device.practice != StudyMarkers.practice(p)) return false;
        boolean screen = device.kind.equals("screen");
        if (screen && (!StudyProgress.has(p, "craft", 2) || !MorphSessions.current(p).form().equals("paper"))) {
            StudyMessages.tell(p, "craft.screen"); return false;
        }
        if (!screen && (!device.kind.equals("workshop") || device.practice || !StudyProgress.has(p, "craft", 4))) {
            StudyMessages.tell(p, "craft.workshop"); return false;
        }
        var sample = screen ? StudySamples.pending(p, "craft") : null;
        if (device.sample != (sample == null ? 0 : sample.amount())
                || sample != null && sample.training() != device.practice) {
            StudyMessages.tell(p, "craft.sample"); return false;
        }
        // Planning is side-effect free outside of this proposed device. Commit owns payment and sample use.
        return plan(p, device, sample == null ? device.direction : sample.direction());
    }

    private static boolean plan(ServerPlayer p, Device device, Vec3 aim) {
        String name = CraftStudies.filter(p);
        if (name.isEmpty()) { StudyMessages.tell(p, "craft.filter"); return false; }
        Sorter sorter = outlets(name, device.pos, aim, device.sample);
        if (sorter == null) { StudyMessages.tell(p, "craft.aim"); return false; }
        Vec3 start = device.pos.add(0, .3, 0);
        if (!StudyParcels.clear(p, start, sorter.first) || !StudyParcels.clear(p, start, sorter.second)) {
            StudyMessages.tell(p, "craft.channel"); return false;
        }
        if (blocked(p, sorter)) { StudyMessages.tell(p, "craft.wound"); return false; }
        device.sorter = sorter;
        return true;
    }

    static boolean nearExit(Sorter sorter, Vec3 point) {
        return point.distanceToSqr(sorter.first) <= 1 || point.distanceToSqr(sorter.second) <= 1;
    }

    private static boolean blocked(ServerPlayer p, Sorter sorter) {
        for (Vec3 at : StudyMarkers.points(p)) if (nearExit(sorter, at)) return true;
        for (Vec3 at : StudyMarkers.wounds(p)) if (nearExit(sorter, at)) return true;
        return false;
    }

    static boolean onBody(ServerPlayer p) {
        if (!StudyProgress.has(p, "craft", 1) || !MorphSessions.current(p).form().equals("paper")) {
            StudyMessages.tell(p, "craft.paper"); return false;
        }
        var paper = new Device("paper", p.position(), p.getLookAngle(), StudyMarkers.practice(p),
                p.level().getGameTime() + 300, 0);
        if (!plan(p, paper, paper.direction)) return false;
        BODY.put(p, paper);
        deployed(p, paper);
        StudyMessages.tell(p, "craft.sort");
        return true;
    }

    static void deployed(ServerPlayer p, Device device) {
        if (device.sorter == null) return;
        cue(p, device.sorter.first, true);
        cue(p, device.sorter.second, false);
    }

    private static void cue(ServerPlayer p, Vec3 at, boolean matches) {
        p.serverLevel().sendParticles(p, matches ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.END_ROD,
                false, at.x, at.y, at.z, 3, .12, .04, .12, .003);
    }

    private static Device attached(ServerPlayer p) {
        Device paper = BODY.get(p);
        if (paper != null && (p.level().getGameTime() >= paper.until || !MorphSessions.current(p).form().equals("paper")
                || p.position().distanceToSqr(paper.pos) > 1.44 || paper.practice != StudyMarkers.practice(p))) {
            clear(p);
            return null;
        }
        return paper;
    }

    static List<Device> current(ServerPlayer p) {
        var devices = StudyDevices.current(p);
        var result = new ArrayList<Device>(devices.size() + 1);
        for (int i = devices.size() - 1; i >= 0; i--) {
            var device = devices.get(i);
            if (device.sorter != null) result.add(device);
        }
        var paper = attached(p);
        if (paper != null) result.add(paper);
        return result;
    }

    static Vec3 feedPoint(ServerPlayer p) {
        for (Device device : current(p)) {
            if (device.practice && !device.paused && device.sorter.input() < 16) return device.pos;
        }
        return null;
    }

    static void pause(ServerPlayer p) {
        var devices = StudyDevices.current(p);
        for (int i = devices.size() - 1; i >= 0; i--) {
            var device = devices.get(i);
            if (device.sorter == null) continue;
            if (p.position().distanceToSqr(device.pos) > 16) { StudyMessages.tell(p, "craft.close"); return; }
            device.paused = !device.paused;
            StudyMessages.tell(p, device.paused ? "craft.paused" : "craft.resumed");
            return;
        }
        StudyMessages.tell(p, "craft.no_machine");
    }

    static void offer(ServerPlayer p, Parcel parcel, List<Device> screens) {
        for (Device device : screens) {
            Sorter sorter = device.sorter;
            if (device.paused || device.practice != parcel.practice() || !sorter.accepts(parcel.id, parcel.amount)
                    || device.pos.distanceToSqr(parcel.pos) > 1.8 * 1.8 || blocked(p, sorter)
                    || !CombatWorld.clear(p, device.pos.add(0, .25, 0), parcel.pos.add(0, .125, 0))) continue;
            boolean matches = parcel.name.equals(sorter.filter);
            if (!parcel.send(p, matches ? sorter.first : sorter.second, device, null)) continue;
            sorter.admit(parcel.id, parcel.amount, matches, p.position().distanceToSqr(device.pos));
            return;
        }
    }

    static void arrived(ServerPlayer p, Parcel parcel, Device device) {
        Sorter sorter = device.sorter;
        if (parcel.sorted || !sorter.arrive(parcel.id)) return;
        parcel.sorted = true;
        cue(p, parcel.pos, parcel.name.equals(sorter.filter));
        if (device.kind.equals("workshop")) {
            int received = parcel.deliver(p);
            sorter.collected(received);
            StudyMessages.tell(p, "craft.deposit", sorter.deposited(), parcel.amount - received);
        }
        if (!sorter.balanced()) return;
        StudyMessages.tell(p, "craft.totals", sorter.input(), sorter.matching(), sorter.other());
        if (device.kind.equals("paper")) {
            StudyFacts.object(p, "separated", device.id);
            return;
        }
        double gap = p.position().distanceToSqr(device.pos);
        if (sorter.remote(gap, 6)) StudyFacts.object(p, "remote_sort", device.id);
        // Decide the tier before recording it. A single delivery can never grant both IV and V.
        if (sorter.remote(gap, 8) && StudyProgress.rank(p, "craft") == 4) {
            StudyFacts.object(p, "balanced", device.id);
        } else if (!blocked(p, sorter) && StudyMarkers.points(p).stream().anyMatch(at -> at.distanceToSqr(device.pos) <= 25)) {
            StudyFacts.object(p, "clean_sort", device.id);
        }
    }

    static void tick(ServerPlayer p) {
        attached(p);
        if (p.tickCount % 10 != 0) return;
        for (Device device : current(p)) if (!device.paused) deployed(p, device);
    }
}

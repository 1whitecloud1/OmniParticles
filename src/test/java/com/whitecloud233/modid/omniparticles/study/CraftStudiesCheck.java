package com.whitecloud233.modid.omniparticles.study;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Run with the mapped 1.20.1 classpath, no client or running world required. */
public final class CraftStudiesCheck {
    private static int checks;
    private static void check(boolean value, String reason) {
        checks++;
        if (!value) throw new AssertionError(reason);
    }

    private static void outlets() {
        Vec3 origin = new Vec3(0, 4, 0);
        Vec3 forward = new Vec3(0, 9, 3);
        check(StudySorting.outlets("stone", origin, new Vec3(0, 1, 0), 0) == null, "vertical heading");
        check(StudySorting.outlets("stone", origin, forward, 2) == null, "unknown beam amount");
        var plain = StudySorting.outlets("stone", origin, forward, 0);
        check(plain.first.equals(new Vec3(-2, 4.3, 0)), "filter side");
        check(plain.second.equals(new Vec3(2, 4.3, 0)), "opposite side");
        var one = StudySorting.outlets("stone", origin, forward, 1);
        check(one.first.equals(new Vec3(0, 4.3, 2)) && one.second.equals(plain.first), "one-layer corner");
        var three = StudySorting.outlets("stone", origin, forward, 3);
        check(three.first.equals(one.first) && three.second.equals(new Vec3(0, 4.3, -2)), "three-layer split");
        check(StudySorting.nearExit(plain, plain.first.add(0, 0, .99)), "wound at matching exit");
        check(StudySorting.nearExit(plain, plain.second), "wound at other exit");
        check(!StudySorting.nearExit(plain, origin), "clear recovery outlet");
    }

    private static void receipts() {
        var sorter = StudySorting.outlets("stone", Vec3.ZERO, new Vec3(0, 0, 1), 0);
        UUID stone = new UUID(0, 1), dirt = new UUID(0, 2), lost = new UUID(0, 3);
        check(!sorter.accepts(stone, -1) && !sorter.accepts(stone, 0) && !sorter.accepts(stone, 17), "invalid batch");
        check(!sorter.arrive(dirt), "no unobserved output");
        sorter.admit(stone, 3, true, 64);
        sorter.admit(stone, 3, false, 0);
        check(sorter.input() == 3 && !sorter.accepts(stone, 1), "duplicate input");
        check(sorter.arrive(stone) && !sorter.arrive(stone) && !sorter.accepts(stone, 1), "exactly one delivery");
        check(sorter.matching() == 3 && sorter.other() == 0 && !sorter.balanced(), "one class cannot pass");
        sorter.admit(dirt, 2, false, 64);
        check(!sorter.balanced() && sorter.arrive(dirt) && sorter.balanced(), "balanced after both docks");
        check(sorter.remote(64, 8) && !sorter.remote(63.99, 8), "owner distance at settlement");
        sorter.admit(lost, 11, true, 36);
        check(!sorter.balanced() && !sorter.accepts(new UUID(0, 4), 1), "lost delivery never credited; hard input cap");
        check(sorter.remote(64, 6) && !sorter.remote(64, 8), "closest distance at admission");
        check(sorter.arrive(lost) && sorter.balanced() && sorter.input() == 16, "all stack amounts counted");
        var other = StudySorting.outlets("stone", Vec3.ZERO, new Vec3(0, 0, 1), 0);
        check(!other.arrive(stone) && other.input() == 0, "receipts isolated by device");
    }

    private static void law() {
        Vec3 normal = new Vec3(0, 0, 1), aim = new Vec3(1, 0, 0);
        Vec3 along = LawStudies.tangent(normal, aim);
        check(along.distanceToSqr(aim) < 1e-10 && along.dot(normal) == 0, "right-facing wall tangent");
        check(LawStudies.tangent(normal, aim.reverse()).dot(aim) == -1, "reversed wall tangent");
        var surface = new LawStudies.Surface(Vec3.ZERO, normal, along, false, true, true, null);
        check(surface.end().horizontalDistance() > 3 && surface.end().y == .28, "paper range and clearance");
        var line = new LawStudies.Slide(Vec3.ZERO, aim, 20);
        check(!line.completed(new Vec3(1.59, 0, 3)) && !line.completed(aim.scale(-2)), "side and reverse steps");
        check(line.completed(aim.scale(1.6)), "minimum forward displacement");
        var zone = new LawStudies.Zone(Vec3.ZERO, 1200);
        check(!zone.safe(new Vec3(1, 30, 0), 5), "vertical movement cannot bypass exclusion");
        check(zone.safe(aim.scale(1.001), 1199) && !zone.safe(aim.scale(3), 1200), "zone radius and deadline");
    }

    private static void harvest() {
        var worker = new StudyHarvest.Receipt(false);
        check(!worker.claim(true) && worker.claim(false) && !worker.claim(false), "one credit per crop batch");
        var farm = new StudyHarvest.Receipt(true);
        check(!farm.claim(false) && farm.claim(true) && !farm.claim(true), "no worker credit while replanting");
        var flags = new StudyHarvest.Accelerated();
        var at = new BlockPos(-31, -10, 29);
        flags.flag(at, true);
        var loaded = StudyHarvest.Accelerated.load(flags.save(new CompoundTag(), null), null);
        check(loaded.contains(at) && !loaded.contains(at.above()), "forced growth persists for the exact crop");
        loaded.flag(at, false);
        check(!loaded.contains(at), "new crop clears the old exclusion");
    }

    public static void main(String[] args) {
        outlets();
        receipts();
        law();
        harvest();
        System.out.println("CraftStudiesCheck passed: " + checks);
    }
}

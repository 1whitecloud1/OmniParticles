package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

/** Law and creation share an owner-only supply of throws, never an inventory of machine items. */
public final class CraftStudies {
    private CraftStudies() {}

    /** One immutable outlet plan and its receipts. No stack is copied into a machine. */
    public static final class Sorter {
        private record Input(int count, boolean matches) {}
        final String filter;
        final Vec3 first, second;
        private final Map<UUID, Input> accepted = new HashMap<>();
        private int input, matching, other, deposited;
        private double minDistanceSqr = Double.POSITIVE_INFINITY;

        Sorter(String filter, Vec3 first, Vec3 second) {
            this.filter = filter;
            this.first = first;
            this.second = second;
        }

        public int input() { return input; }
        public int matching() { return matching; }
        public int other() { return other; }
        public int deposited() { return deposited; }

        boolean accepts(UUID id, int count) {
            return count > 0 && count <= 16 - input && !accepted.containsKey(id);
        }

        void admit(UUID id, int count, boolean matches, double gap) {
            if (!accepts(id, count)) return;
            accepted.put(id, new Input(count, matches));
            input += count;
            minDistanceSqr = Math.min(minDistanceSqr, gap);
        }

        boolean arrive(UUID id) {
            // Keep the key until the device expires. Failed routes leave unmatched inputs,
            // and neither a second admission nor a repeated callback can balance the books.
            Input ticket = accepted.replace(id, null);
            if (ticket == null) return false;
            if (ticket.matches) matching += ticket.count;
            else other += ticket.count;
            return true;
        }

        void collected(int amount) { deposited += amount; }
        boolean balanced() { return matching > 0 && other > 0 && matching + other == input; }
        boolean remote(double gap, int blocks) { return Math.min(minDistanceSqr, gap) >= blocks * blocks; }
    }

    public static boolean command(ServerPlayer p, String[] words) {
        if (words.length == 1 && words[0].equals("take")) {
            CraftMaterials.take(p);
            return true;
        }
        if (!StudyProgress.active(p) || StudySpace.busy(p)) return false;
        if (words.length == 2 && words[0].equals("farm")) {
            if (!words[1].equals("on") && !words[1].equals("off")) return false;
            StudyHarvest.enable(p, words[1].equals("on"));
            return true;
        }
        if (words.length == 1 && words[0].equals("stash")) {
            CraftMaterials.stash(p);
            return true;
        }
        if (!StudySpace.micro(p)) return false;
        if (words.length == 2 && words[0].equals("redirect")) {
            if (LawStudies.prepare(p, words[1])) StudySorting.clear(p);
            return true;
        }
        if (words.length != 1) return false;
        switch (words[0]) {
            case "toss" -> CraftMaterials.toss(p);
            case "feed" -> feed(p);
            case "filter" -> choose(p);
            case "sort" -> {
                if (StudySamples.pending(p, "law") != null) StudyMessages.tell(p, "craft.pending_law");
                else if (StudySorting.onBody(p)) LawStudies.closeSurface(p);
            }
            case "pause" -> StudySorting.pause(p);
            default -> { return false; }
        }
        return true;
    }

    private static void choose(ServerPlayer p) {
        if (!StudyProgress.has(p, "craft", 1) || !MorphSessions.current(p).form().equals("paper")) {
            StudyMessages.tell(p, "craft.paper");
            return;
        }
        var stack = p.getMainHandItem();
        if (!CraftMaterials.ordinary(stack)) { StudyMessages.tell(p, "craft.ordinary"); return; }
        StudyProgress.data(p).putString("filter", CraftMaterials.name(stack));
        StudyMessages.tell(p, "craft.selected", stack.getHoverName());
    }

    private static void feed(ServerPlayer p) {
        if (!StudyMarkers.practice(p)) { StudyMessages.tell(p, "craft.drill"); return; }
        var surface = LawStudies.surface(p);
        Vec3 start = surface == null ? StudySorting.feedPoint(p) : surface.origin();
        if (start == null) { StudyMessages.tell(p, "craft.no_target"); return; }
        StudyParcels.project(p, start.add(0, .34, 0));
    }

    public static boolean stored(ServerPlayer p) { return CraftMaterials.stored(p); }
    public static boolean farm(ServerPlayer p) { return StudyHarvest.enabled(p); }
    public static String filter(ServerPlayer p) { return StudyProgress.data(p).getString("filter"); }
    public static boolean prepare(ServerPlayer p, StudyDevices.Device device) { return StudySorting.prepare(p, device); }
    public static void deployed(ServerPlayer p, StudyDevices.Device device) { StudySorting.deployed(p, device); }
    public static boolean ownThrow(ServerPlayer p, ItemEntity item) { return StudyParcels.owned(p, item) != null; }
    public static void hold(ServerPlayer p, ItemEntity item, boolean held) {
        var parcel = StudyParcels.owned(p, item);
        if (parcel != null) parcel.held = held;
    }

    public static void tick(ServerPlayer p) {
        LawStudies.tick(p);
        StudySorting.tick(p);
        StudyParcels.tick(p);
        StudyHarvest.tick(p);
    }

    public static void clear(ServerPlayer p) {
        LawStudies.clear(p);
        StudySorting.clear(p);
        StudyParcels.clear(p);
        StudyHarvest.clear(p);
    }
}

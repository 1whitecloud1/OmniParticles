package com.whitecloud233.modid.omniparticles.growth;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Server-independent rules. The AddOn's 30 Hz clocks are expressed at 20 TPS here. */
final class GrowthRules {
    static final List<String> BODIES = List.of("cube", "ball", "paper", "ribbon", "puddle", "swarm", "sand", "shell");
    static final List<String> GOALS = List.of("deconstruct", "ball", "big", "small", "paper", "wings", "camouflage",
            "ribbon", "tether", "puddle", "sand", "shell", "claw", "cannon", "swarm", "scout", "decoy", "transfer",
            "singularity", "halo", "large");
    static final Set<String> FREE = Set.of("", "native", "human", "cube", "boat", "mixture", "wounds");
    static final List<String> DEFAULT_SLOTS = List.of("cube", "", "");
    static final Set<Integer> RESERVES = Set.of(0, 10, 25, 40, 50, 75);
    static final int COATING = 2, SCALE = 4, DRY = 4;
    static final int RELAY_TICKS = 80, AUTO_INTERVAL = 200, FLIGHT_PERIOD = 80;
    static final int CONFIRM_TICKS = 200, COMBAT_TICKS = 160, PREPARE_TICKS = 20;
    private static final String ID = "[a-z0-9_.-]+:[a-z0-9_./-]+";
    private static final Pattern BLOCK = Pattern.compile("block\\|" + ID);
    private static final Pattern ENTITY = Pattern.compile("entity\\|" + ID + "\\|[0-9]{1,10}");

    private GrowthRules() {}

    static int entry(String kind) {
        return switch (kind) {
            case "cube", "ball", "paper", "puddle", "block" -> 4;
            case "ribbon", "sand" -> 6;
            case "shell", "swarm", "functional", "entity" -> 8;
            case "large" -> 12;
            case "boss" -> 16;
            default -> 0;
        };
    }

    static int body(String target, boolean prepared, boolean dry, boolean relay) {
        int price = entry(target);
        if (price == 0) return 0;
        if (dry && target.equals("puddle")) price += DRY;
        return Math.max(1, price - (prepared ? 2 : 0) - (relay ? 2 : 0));
    }

    static int resize(float before, float after) { return after != 1f && before != after ? SCALE : 0; }

    static int mimic(String oldTarget, String oldKind, String target, String kind, boolean prepared) {
        if (target.equals(oldTarget)) {
            // Appearance and workstation are two uses of one block, not two full purchases.
            return target.startsWith("block|") ? Math.max(0, entry(kind) - entry(oldKind)) : 0;
        }
        return entry(kind) - (prepared ? 2 : 0);
    }

    static boolean validMimic(String target, String kind) {
        if (target == null || target.length() > 256 || kind == null) return false;
        return switch (kind) {
            case "block", "functional" -> BLOCK.matcher(target).matches();
            case "entity", "large", "boss" -> ENTITY.matcher(target).matches();
            default -> false;
        };
    }

    static String id(String target) {
        int start = target.indexOf('|') + 1, end = target.indexOf('|', start);
        return target.substring(start, end < 0 ? target.length() : end);
    }

    static boolean validSlot(String target) {
        return target.isEmpty() || BODIES.contains(target) || validMimic(target, "entity") || validMimic(target, "block");
    }

    static List<String> swap(List<String> slots, int index, String value) {
        var next = new ArrayList<>(slots);
        int other = slots.indexOf(value);
        if (!value.isEmpty() && other >= 0) next.set(other, slots.get(index));
        next.set(index, value);
        return List.copyOf(next);
    }

    static boolean auto(boolean consent, boolean prepared, long now, long next, int mass, int reserve, int price) {
        // A zero-price lookup probes just the user's preparation, never consuming an event.
        return consent && prepared && (price == 0 || price > 0 && now >= next && mass - price >= reserve);
    }

    static int organs(Set<String> known) {
        if (known.contains("third")) return 3;
        return BODIES.stream().filter(known::contains).count() >= 3 ? 2 : 1;
    }

    /** Facts are commutative except for a survey: it must follow the scout's first completed recall. */
    static Set<String> additions(Set<String> known, String evidence) {
        var all = new TreeSet<>(known);
        if (evidence.equals("survey")) {
            if (known.contains("decoy")) all.add("transfer");
        } else all.add(evidence);
        if (all.contains("cobble")) {
            if (all.contains("stone")) all.add("shell");
            if (all.contains("wall_hit")) all.add("cannon");
        }
        if (all.contains("plant") && all.contains("flower") && all.contains("leaf")) all.add("swarm");
        all.removeAll(known);
        return all;
    }

    static String material(String id) {
        if (!id.startsWith("minecraft:")) return "";
        String path = id.substring(10);
        if (path.endsWith("_tulip")) return "flower";
        if (path.endsWith("_leaves")) return "leaf";
        return switch (path) {
            case "yellow_flower", "red_flower", "poppy", "dandelion", "cornflower", "blue_orchid", "allium",
                    "azure_bluet", "lily_of_the_valley", "oxeye_daisy", "sunflower", "peony", "lilac", "rose_bush",
                    "torchflower", "wither_rose", "pink_petals" -> "flower";
            case "leaves", "leaves2" -> "leaf";
            case "stone", "cobblestone", "deepslate", "cobbled_deepslate", "andesite", "diorite", "granite" -> "stone";
            case "sand", "red_sand", "gravel" -> "soil|" + path;
            case "vine" -> "vine";
            default -> "";
        };
    }

    static boolean plant(String id) {
        if (!id.startsWith("minecraft:")) return false;
        String material = material(id);
        return material.equals("flower") || material.equals("leaf") || id.endsWith("_sapling") || switch (id.substring(10)) {
            case "sapling", "wheat_seeds", "apple", "wheat", "carrot", "potato" -> true;
            default -> false;
        };
    }
}

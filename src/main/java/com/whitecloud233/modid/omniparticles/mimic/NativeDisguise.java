package com.whitecloud233.modid.omniparticles.mimic;

import java.util.Set;

/** The object mask is deliberately not "anything nonliving": shots and lit explosives are targets. */
final class NativeDisguise {
    private static final Set<String> OBJECTS = Set.of(
        "armor_stand", "painting", "frame", "glow_frame", "leash_knot", "shield",
        "item", "xp_orb", "falling_block", "moving_block", "ender_crystal",
        "boat", "chest_boat", "minecart", "chest_minecart", "hopper_minecart",
        "furnace_minecart", "command_block_minecart");

    private NativeDisguise() {}

    static boolean object(String species) { return OBJECTS.contains(species); }

    static boolean same(String form, String observer) {
        return species(form).equals(species(observer));
    }

    private static String species(String id) {
        return switch (id) {
            case "killer_rabbit" -> "rabbit";
            case "ghastling" -> "happy_ghast";
            default -> id;
        };
    }
}

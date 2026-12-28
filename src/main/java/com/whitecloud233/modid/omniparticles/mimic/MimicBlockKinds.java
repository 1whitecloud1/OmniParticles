package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bedrock functional families are identified by actual sampled Java blocks, not client names. */
public final class MimicBlockKinds {
    private static final ResourceLocation CRAFTER = ResourceLocation.fromNamespaceAndPath("omniparticles", "crafter");
    private static final Map<String, String> DIRECT = new HashMap<>();
    private static final Map<String, String> ALIASES = Map.ofEntries(
        Map.entry("slime_block", "slime"), Map.entry("magma_block", "magma"), Map.entry("cobweb", "web"),
        Map.entry("note_block", "noteblock"), Map.entry("spawner", "mob_spawner"),
        Map.entry("glowstone", "illuminant"), Map.entry("sea_lantern", "illuminant"),
        Map.entry("jack_o_lantern", "illuminant"), Map.entry("wet_sponge", "sponge"),
        Map.entry("trapped_chest", "chest"), Map.entry("calibrated_sculk_sensor", "sculk_sensor"));
    private static final List<Map.Entry<String, String>> SUFFIX = List.of(
        Map.entry("_shulker_box", "shulker_box"), Map.entry("_button", "button"),
        Map.entry("_pressure_plate", "pressure_plate"), Map.entry("_anvil", "anvil"),
        Map.entry("_bed", "bed"), Map.entry("_froglight", "illuminant"),
        Map.entry("_cauldron", "cauldron"), Map.entry("_lightning_rod", "lightning_rod")
    );

    static {
        for (var group : MimicDefinitions.blockFamilies()) for (String member : group) DIRECT.put(member, member);
    }

    private MimicBlockKinds() {}

    public static String of(BlockState state) {
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (CRAFTER.equals(key)) return "crafter";
        if (!"minecraft".equals(key.getNamespace()) || "crafter".equals(key.getPath())) return "";
        String path = key.getPath();
        String direct = DIRECT.getOrDefault(path, ALIASES.get(path));
        if (direct != null) return direct;
        for (var entry : SUFFIX) if (path.endsWith(entry.getKey())) return entry.getValue();
        return "";
    }

    static ResourceLocation example(String member) {
        if ("crafter".equals(member)) return CRAFTER;
        String key = switch (member) {
            case "slime" -> "slime_block";
            case "magma" -> "magma_block";
            case "web" -> "cobweb";
            case "noteblock" -> "note_block";
            case "mob_spawner" -> "spawner";
            case "bed" -> "white_bed";
            case "button" -> "stone_button";
            case "pressure_plate" -> "stone_pressure_plate";
            case "illuminant" -> "glowstone";
            default -> member;
        };
        return new ResourceLocation("minecraft", key);
    }
}

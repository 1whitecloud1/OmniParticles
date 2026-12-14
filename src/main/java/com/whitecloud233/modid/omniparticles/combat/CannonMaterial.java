package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.elements.Element;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Bedrock matter.py's colour/category and the original morph_atlas's rows.
 * Block texture indices are visual only; MatterCannon still owns gameplay classification. */
record CannonMaterial(int tile,int ink,int category,int grains,Element natural) {
    private static final int STONE=0,ICE=1,SAND=2,MAGMA=3,METAL=4,BOUNCY=5,COMMON=6;
    private static final int[] COLOR={0x898782,0x92d9fa,0xe5cb8e,0xa14224,0xaab7c4,0x81ba59,0x8d7355};
    // block_tiles.py sha256 48d0b29b82e31e9ae8a11c3d7be79c3475832f995c6fe31898948d9a9e849424
    private static final String[] TILES={
        "grass_block", "oak_log", "dirt", "stone", "birch_log", "spruce_log",
        "acacia_log", "acacia_planks", "acacia_wood", "amethyst_block", "ancient_debris", "andesite",
        "bamboo_block", "bamboo_mosaic", "bamboo_planks", "basalt", "bedrock", "birch_planks",
        "birch_wood", "black_concrete", "black_concrete_powder", "black_terracotta", "black_wool", "blackstone",
        "blue_concrete", "blue_concrete_powder", "blue_terracotta", "blue_wool", "bone_block", "brain_coral_block",
        "brick_block", "brown_concrete", "brown_concrete_powder", "brown_terracotta", "brown_wool", "bubble_coral_block",
        "budding_amethyst", "calcite", "cherry_log", "cherry_planks", "cherry_wood", "chiseled_copper",
        "chiseled_nether_bricks", "chiseled_red_sandstone", "chiseled_resin_bricks", "chiseled_sandstone", "chiseled_stone_bricks", "chiseled_tuff",
        "chiseled_tuff_bricks", "clay", "coal_block", "coal_ore", "coarse_dirt", "cobbled_deepslate",
        "cobblestone", "copper_block", "copper_ore", "cracked_deepslate_bricks", "cracked_deepslate_tiles", "cracked_nether_bricks",
        "cracked_polished_blackstone_bricks", "cracked_stone_bricks", "crimson_nylium", "crimson_planks", "crying_obsidian", "cut_copper",
        "cut_red_sandstone", "cut_sandstone", "cyan_concrete", "cyan_concrete_powder", "cyan_terracotta", "cyan_wool",
        "dark_oak_log", "dark_oak_planks", "dark_oak_wood", "dark_prismarine", "dead_brain_coral_block", "dead_bubble_coral_block",
        "dead_fire_coral_block", "dead_horn_coral_block", "dead_tube_coral_block", "deepslate", "deepslate_bricks", "deepslate_coal_ore",
        "deepslate_copper_ore", "deepslate_diamond_ore", "deepslate_emerald_ore", "deepslate_gold_ore", "deepslate_iron_ore", "deepslate_lapis_ore",
        "deepslate_redstone_ore", "deepslate_tiles", "diamond_block", "diamond_ore", "diorite", "dirt_with_roots",
        "dried_kelp_block", "emerald_block", "emerald_ore", "end_bricks", "end_stone", "exposed_chiseled_copper",
        "exposed_copper", "exposed_cut_copper", "fire_coral_block", "gilded_blackstone", "gold_block", "gold_ore",
        "granite", "gravel", "gray_concrete", "gray_concrete_powder", "gray_terracotta", "gray_wool",
        "green_concrete", "green_concrete_powder", "green_terracotta", "green_wool", "hardened_clay", "horn_coral_block",
        "infested_chiseled_stone_bricks", "infested_cracked_stone_bricks", "infested_mossy_stone_bricks", "infested_stone_bricks", "iron_block", "iron_ore",
        "jungle_log", "jungle_planks", "jungle_wood", "lapis_block", "lapis_ore", "light_blue_concrete",
        "light_blue_concrete_powder", "light_blue_terracotta", "light_blue_wool", "light_gray_concrete", "light_gray_concrete_powder", "light_gray_terracotta",
        "light_gray_wool", "lime_concrete", "lime_concrete_powder", "lime_terracotta", "lime_wool", "lit_deepslate_redstone_ore",
        "lit_redstone_ore", "magenta_concrete", "magenta_concrete_powder", "magenta_terracotta", "magenta_wool", "mangrove_log",
        "mangrove_planks", "mangrove_wood", "melon_block", "moss_block", "mossy_cobblestone", "mossy_stone_bricks",
        "mud", "mud_bricks", "nether_brick", "nether_gold_ore", "nether_wart_block", "netherite_block",
        "netherrack", "oak_planks", "oak_wood", "obsidian", "orange_concrete", "orange_concrete_powder",
        "orange_terracotta", "orange_wool", "oxidized_chiseled_copper", "oxidized_copper", "oxidized_cut_copper", "packed_mud",
        "pale_moss_block", "pale_oak_log", "pale_oak_planks", "pale_oak_wood", "pink_concrete", "pink_concrete_powder",
        "pink_terracotta", "pink_wool", "polished_andesite", "polished_basalt", "polished_blackstone", "polished_blackstone_bricks",
        "polished_deepslate", "polished_diorite", "polished_granite", "polished_tuff", "prismarine_bricks", "purple_concrete",
        "purple_concrete_powder", "purple_terracotta", "purple_wool", "purpur_block", "purpur_pillar", "quartz_block",
        "quartz_bricks", "quartz_ore", "quartz_pillar", "raw_copper_block", "raw_gold_block", "raw_iron_block",
        "red_concrete", "red_concrete_powder", "red_nether_brick", "red_sand", "red_sandstone", "red_terracotta",
        "red_wool", "redstone_ore", "reinforced_deepslate", "resin_block", "resin_bricks", "sand",
        "sandstone", "smooth_basalt", "smooth_quartz", "smooth_red_sandstone", "smooth_sandstone", "smooth_stone",
        "spruce_planks", "spruce_wood", "stone_bricks", "stripped_acacia_log", "stripped_acacia_wood", "stripped_bamboo_block",
        "stripped_birch_log", "stripped_birch_wood", "stripped_cherry_log", "stripped_cherry_wood", "stripped_crimson_hyphae", "stripped_crimson_stem",
        "stripped_dark_oak_log", "stripped_dark_oak_wood", "stripped_jungle_log", "stripped_jungle_wood", "stripped_mangrove_log", "stripped_mangrove_wood",
        "stripped_oak_log", "stripped_oak_wood", "stripped_pale_oak_log", "stripped_pale_oak_wood", "stripped_spruce_log", "stripped_spruce_wood",
        "stripped_warped_hyphae", "stripped_warped_stem", "tube_coral_block", "tuff", "tuff_bricks", "warped_nylium",
        "warped_planks", "waxed_chiseled_copper", "waxed_copper", "waxed_cut_copper", "waxed_exposed_chiseled_copper", "waxed_exposed_copper",
        "waxed_exposed_cut_copper", "waxed_oxidized_chiseled_copper", "waxed_oxidized_copper", "waxed_oxidized_cut_copper", "waxed_weathered_chiseled_copper", "waxed_weathered_copper",
        "waxed_weathered_cut_copper", "weathered_chiseled_copper", "weathered_copper", "weathered_cut_copper", "white_concrete", "white_concrete_powder",
        "white_terracotta", "white_wool", "yellow_concrete", "yellow_concrete_powder", "yellow_terracotta", "yellow_wool",
    };
    private static final Map<String,Integer> ROWS=rows();
    private static final Set<String> ROCKS=Set.of("stone","cobblestone","deepslate","cobbled_deepslate","granite",
            "andesite","diorite","tuff","calcite","sandstone","red_sandstone","basalt","end_stone");
    private static final Set<String> FROZEN=Set.of("ice","packed_ice","blue_ice","frosted_ice","powder_snow");
    private static final Set<String> DUST=Set.of("sand","red_sand","gravel");
    private static final Set<String> HOT=Set.of("magma","magma_block","netherrack","blackstone");
    private static final Set<String> DENSE=Set.of("obsidian","crying_obsidian","iron_block","gold_block",
            "diamond_block","emerald_block","netherite_block","raw_copper_block","raw_gold_block",
            "raw_iron_block","amethyst_block");
    private static final Set<String> SPRING=Set.of("slime","slime_block","honey_block");
    private static final Map<String,Integer> TINT=Map.ofEntries(
            Map.entry("obsidian",0x332747),Map.entry("iron_block",0xd4d7d5),Map.entry("gold_block",0xf7d240),
            Map.entry("copper_block",0xc87851),Map.entry("grass",0x719545),Map.entry("grass_block",0x719545),
            Map.entry("short_grass",0x719545),Map.entry("tall_grass",0x719545),Map.entry("snow",0xf6fbff),
            Map.entry("snow_layer",0xf6fbff),Map.entry("powder_snow",0xf6fbff),Map.entry("honey_block",0xe8a638),
            Map.entry("amethyst_block",0xa184c8),Map.entry("diamond_block",0x62dfd7),Map.entry("red_sand",0xbd7345),
            Map.entry("exposed_copper",0xa17e61),Map.entry("weathered_copper",0x67a185),
            Map.entry("oxidized_copper",0x55a387));
    private static final Map<String,String> ALIASES=Map.of(
            "bricks","brick_block","waxed_copper_block","waxed_copper");

    static CannonMaterial of(BlockState state) {
        var key=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path=key.getPath(), bare=path.replace("waxed_","");
        int category=path.endsWith("_ore")?STONE:FROZEN.contains(path)?ICE:DUST.contains(path)?SAND:
                HOT.contains(path)?MAGMA:DENSE.contains(path)||isCopper(bare)?METAL:
                SPRING.contains(path)?BOUNCY:ROCKS.contains(path)?STONE:COMMON;
        String tint=bare.replace("cut_copper","copper");
        if(tint.equals("copper")) tint="copper_block";
        int ink=TINT.getOrDefault(tint,path.contains("leaves")?0x668248:COLOR[category]);
        Element natural=natural(path,category);
        // Server's source material resolves shape atlas rows >=512 without a
        // six-face sheet; those draw flat ink. Unknown Java materials likewise
        // never sample a misleading Bedrock texture or the owner's skin.
        int tile=key.getNamespace().equals("minecraft")
                ?ROWS.getOrDefault(path,ROWS.getOrDefault(ALIASES.getOrDefault(path,""),-1)):-1;
        int grains=category==METAL||path.endsWith("_ore")||path.startsWith("magma")?120:
                ROCKS.contains(path)||HOT.contains(path)||category==ICE&&!path.equals("powder_snow")?75:50;
        return new CannonMaterial(tile,ink,category,grains,natural);
    }

    boolean matches(Element coat) {
        if(coat==null) return false;
        if(coat==natural) return true;
        return switch(coat) {
            case STEAM -> category==MAGMA||category==ICE;
            case STORM -> category==METAL;
            case PULSE -> category==BOUNCY;
            case WATER -> category==ICE;
            case AMBER -> category==BOUNCY||category==SAND;
            default -> false;
        };
    }

    private static boolean isCopper(String path) {
        return path.equals("copper_block")||path.endsWith("copper")&&!path.contains("chiseled");
    }

    private static Element natural(String path,int category) {
        if(path.equals("powder_snow")||HOT.contains(path))return Element.STEAM;
        if(path.equals("honey_block")||path.equals("amethyst_block"))return Element.AMBER;
        if(path.startsWith("slime"))return Element.PULSE;
        if(path.endsWith("_leaves")||path.endsWith("_log")||path.endsWith("_wood")
                ||path.startsWith("grass")||path.startsWith("moss")||path.startsWith("bamboo")
                ||path.equals("hay_block")||path.equals("short_grass")||path.equals("tall_grass"))return Element.LANTERN;
        return switch(category) {
            case ICE -> Element.WATER; case MAGMA -> Element.STEAM; case METAL -> Element.STORM;
            case BOUNCY -> Element.PULSE; case SAND -> Element.AMBER; default -> null;
        };
    }

    private static Map<String,Integer> rows() {
        var map=new HashMap<String,Integer>();
        for(int i=0;i<TILES.length;i++)map.put(TILES[i],i);
        return Map.copyOf(map);
    }
}

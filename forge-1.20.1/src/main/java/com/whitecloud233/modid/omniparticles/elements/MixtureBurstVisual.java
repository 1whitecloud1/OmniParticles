package com.whitecloud233.modid.omniparticles.elements;

import com.google.gson.JsonParser;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Original mode 7 kind 3, from the accepted shell/core burst only. No effects or damage decisions. */
final class MixtureBurstVisual {
    private static final float[] ZERO={0,0,0,0};
    private static final String[] SUFFIX={"","_top","_side","_block","_bottom","_still"};
    private static final Map<String,String> ALIAS=Map.ofEntries(
        Map.entry("grass","grass_top"),Map.entry("grass_block","grass_top"),Map.entry("honey_block","honey_top"),
        Map.entry("magma_block","magma"),Map.entry("snow_layer","snow"),Map.entry("grass_path","dirt"),
        Map.entry("dirt_path","dirt"),Map.entry("terracotta","hardened_clay"),Map.entry("bricks","brick"),
        Map.entry("white_wool","wool_colored_white"),Map.entry("powder_snow_bucket","powder_snow"),
        Map.entry("flowering_azalea_leaves","azalea_leaves_flowered"),Map.entry("short_grass","tallgrass"));
    private static final Map<String,String> BIOME_ALIAS=Map.of(
        "snowy_taiga","cold_taiga","snowy_beach","cold_beach","old_growth_birch_forest","birch_forest_mutated",
        "old_growth_pine_taiga","mega_taiga","old_growth_spruce_taiga","mega_taiga");
    private static final Set<String> FOLIAGE=Set.of("oak_leaves","jungle_leaves","acacia_leaves","dark_oak_leaves","mangrove_leaves","vine");
    private static final Set<String> GRASS=Set.of("grass","grass_block","short_grass","tall_grass","fern","large_fern");
    private static final Data LOOKUP=load();
    private record Data(Map<String,Integer> rgb,Map<String,int[]> biome) {}
    private MixtureBurstVisual() {}

    static void emit(ServerPlayer p,Element element,boolean preset) {
        int shell=tint(p,ElementLoadout.visualMaterial(p,element,true));
        int core=tint(p,ElementLoadout.visualMaterial(p,element,false));
        int recipe=!preset?0:switch(element){
            case STEAM->1;case PULSE->2;case LANTERN->3;case STORM->4;case WATER->5;case AMBER->6;
        };
        BedrockFxWire.send(p,7,3,p.position(),new float[]{shell,core,16*(preset?4f:2.4f),recipe},
            ZERO,ZERO,1.2f,true);
    }

    private static int tint(ServerPlayer p,String key) {
        String name=key.contains(":")?key.substring(key.indexOf(':')+1):key;
        int plain=plain(name);
        if(name.equals("spruce_leaves"))return multiply(plain,0x619961);
        if(name.equals("birch_leaves"))return multiply(plain,0x80a755);
        if(GRASS.contains(name))return multiply(plain,biome(p,0));
        if(FOLIAGE.contains(name))return multiply(plain,biome(p,1));
        return plain;
    }

    private static int plain(String name) {
        if(name.equals("water")||name.equals("flowing_water"))return 0x3f76e4;
        if(name.equals("lava")||name.equals("flowing_lava"))return 0xd96415;
        for(String base:new String[]{ALIAS.getOrDefault(name,name),name})
            for(String suffix:SUFFIX){
                Integer color=LOOKUP.rgb.get(base+suffix);
                if(color!=null)return color;
            }
        // Same unknown-material swatch the source uses when no texture color was found.
        return 0x9fa6ad;
    }

    private static int biome(ServerPlayer p,int channel) {
        var at=p.blockPosition();
        var world=p.serverLevel();
        var fallback=LOOKUP.biome.get("plains");
        int red=0,green=0,blue=0,total=0;
        for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++) {
            var where=at.offset(dx,0,dz);
            if(!world.hasChunkAt(where))continue;
            String id=world.getBiome(where).unwrapKey().map(key->key.location().getPath()).orElse("plains");
            int color=LOOKUP.biome.getOrDefault(BIOME_ALIAS.getOrDefault(id,id),fallback)[channel];
            int weight=(2-Math.abs(dx))*(2-Math.abs(dz));
            red+=(color>>16&255)*weight;
            green+=(color>>8&255)*weight;
            blue+=(color&255)*weight;
            total+=weight;
        }
        return total==0?fallback[channel]:(red/total<<16)|(green/total<<8)|blue/total;
    }

    private static int multiply(int plain,int tint) {
        int result=0;
        for(int shift:new int[]{16,8,0})result|=((plain>>shift&255)*(tint>>shift&255)/255)<<shift;
        return result;
    }

    private static Data load() {
        try(var stream=MixtureBurstVisual.class.getResourceAsStream("/data/omniparticles/render/bedrock_mix_tints.json")) {
            if(stream==null)throw new IllegalStateException("Missing Bedrock material shade table");
            var json=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String,Integer> rgb=new java.util.HashMap<>();
            Map<String,int[]> biome=new java.util.HashMap<>();
            json.getAsJsonObject("colors").entrySet().forEach(e->rgb.put(e.getKey(),e.getValue().getAsInt()));
            json.getAsJsonObject("biomes").entrySet().forEach(e->{
                var row=e.getValue().getAsJsonArray();
                biome.put(e.getKey(),new int[]{row.get(0).getAsInt(),row.get(1).getAsInt(),row.get(2).getAsInt()});
            });
            return new Data(Map.copyOf(rgb),Map.copyOf(biome));
        }catch(java.io.IOException|RuntimeException ex) {
            throw new IllegalStateException("Cannot read mixture shader's source swatches",ex);
        }
    }
}

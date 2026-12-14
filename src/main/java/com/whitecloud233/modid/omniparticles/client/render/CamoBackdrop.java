package com.whitecloud233.modid.omniparticles.client.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Bedrock client/grains/camo.py: four independent rays for this observer, 3/30 s refresh,
 * 1/2 easing, the same source texture swatches and nine-cell weighted biome tints. */
final class CamoBackdrop {
    private static final Map<AbstractClientPlayer,Row> CACHE=new WeakHashMap<>();
    private static JsonObject blocks,biomes;
    private static final int[] GRAY={0x808080,0x808080,0x808080,0x808080};
    private static final Map<String,String> BIOME_NAMES=Map.ofEntries(
        Map.entry("swamp","swampland"),Map.entry("old_growth_birch_forest","birch_forest_mutated"),
        Map.entry("dark_forest","roofed_forest"),Map.entry("snowy_taiga","cold_taiga"),Map.entry("snowy_plains","ice_plains"),
        Map.entry("sparse_jungle","jungle_edge"),Map.entry("old_growth_pine_taiga","mega_taiga"),
        Map.entry("old_growth_spruce_taiga","redwood_taiga_mutated"),Map.entry("stony_shore","stone_beach"),
        Map.entry("snowy_beach","cold_beach"),Map.entry("windswept_hills","extreme_hills"),Map.entry("windswept_forest","extreme_hills_plus_trees"),
        Map.entry("badlands","mesa"),Map.entry("eroded_badlands","mesa_bryce"),Map.entry("wooded_badlands","mesa_plateau_stone"),
        Map.entry("mushroom_fields","mushroom_island"),Map.entry("nether_wastes","hell"),Map.entry("soul_sand_valley","soulsand_valley"));
    private static class Row{long last=-100;boolean primed;final double[][] channels=new double[4][3];final int[] values=new int[4];}
    private CamoBackdrop(){}
    static void forget(AbstractClientPlayer p){CACHE.remove(p);}
    private static void load(){
        if(blocks!=null)return;
        try(var in=CamoBackdrop.class.getResourceAsStream("/assets/omniparticles/disguise/camo_palette.json");
            var r=new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)){
            var data=JsonParser.parseReader(r).getAsJsonObject();blocks=data.getAsJsonObject("blocks");biomes=data.getAsJsonObject("biomes");
        }catch(IOException ex){throw new java.io.UncheckedIOException(ex);}
    }
    static int[] sample(AbstractClientPlayer p,float scale,float pt){
        var mc=Minecraft.getInstance();var world=mc.level;if(world==null)return GRAY;
        Row row=CACHE.computeIfAbsent(p,k->new Row());long now=p.tickCount;
        if(row.primed&&now>=row.last&&now-row.last<2)return row.values;
        load();var cam=mc.gameRenderer.getMainCamera();var f=cam.getLookVector();
        Vec3 eye=cam.getPosition(),forward=new Vec3(f.x(),f.y(),f.z()).normalize(),right=new Vec3(-forward.z,0,forward.x).normalize();
        if(right.lengthSqr()<.001)right=new Vec3(-1,0,0);
        var up=right.cross(forward).normalize();Vec3 foot=p.getPosition(pt),center=foot.add(0,scale,0);
        boolean inside=p==mc.player&&eye.distanceToSqr(center)<scale*scale;
        int[] tint=tints(world,BlockPos.containing(foot));
        for(int i=0;i<4;i++){
            Vec3 point=center.add(right.scale(((i&1)==0?-.25:.25)*scale)).add(up.scale((i<2?-.5:.5)*scale));
            Vec3 dir=inside?forward:point.subtract(eye).normalize();if(dir.lengthSqr()<.001)dir=forward;
            int rgb=behind(world,point,dir,eye,pt,tint);
            int packed=0;for(int c=0;c<3;c++){int q=(rgb>>(16-8*c))&255;
                row.channels[i][c]=row.primed?(row.channels[i][c]+q)*.5:q;packed=(packed<<8)|(int)(row.channels[i][c]+.5);}
            row.values[i]=packed;
        }row.primed=true;row.last=now;return row.values;
    }
    private static int behind(ClientLevel w,Vec3 point,Vec3 d,Vec3 eye,float pt,int[] tint){
        Vec3 start=point.add(d.scale(.3));int x=(int)Math.floor(start.x),y=(int)Math.floor(start.y),z=(int)Math.floor(start.z);
        int sx=d.x>0?1:d.x<0?-1:0,sy=d.y>0?1:d.y<0?-1:0,sz=d.z>0?1:d.z<0?-1:0;
        double dx=sx==0?1e30:Math.abs(1/d.x),dy=sy==0?1e30:Math.abs(1/d.y),dz=sz==0?1e30:Math.abs(1/d.z);
        double tx=sx==0?1e30:((sx>0?x+1:x)-start.x)/d.x,ty=sy==0?1e30:((sy>0?y+1:y)-start.y)/d.y,tz=sz==0?1e30:((sz>0?z+1:z)-start.z)/d.z;
        for(int steps=0;steps<29;steps++){
            var pos=new BlockPos(x,y,z);if(!w.hasChunkAt(pos))break;
            var state=w.getBlockState(pos);
            if(!state.isAir()&&!state.is(Blocks.STRUCTURE_VOID)&&!state.is(Blocks.BARRIER)&&!state.is(Blocks.LIGHT))return block(state,tint);
            double edge=Math.min(tx,Math.min(ty,tz));if(edge>7.7)break;
            if(tx<=edge+1e-10){x+=sx;tx+=dx;}if(ty<=edge+1e-10){y+=sy;ty+=dy;}if(tz<=edge+1e-10){z+=sz;tz+=dz;}
        }
        Vec3 sky=w.getSkyColor(eye,pt);return channel(sky.x)<<16|channel(sky.y)<<8|channel(sky.z);
    }
    private static int channel(double x){return Math.max(0,Math.min(255,(int)(x*255+.5)));}
    private static int[] tints(ClientLevel w,BlockPos pos){
        int[][] rgb=new int[2][3];
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            String name=w.getBiome(pos.offset(x,0,z)).unwrapKey().map(key->key.location().getPath()).orElse("plains");
            var entry=biomes.getAsJsonArray(BIOME_NAMES.getOrDefault(name,name));if(entry==null)entry=biomes.getAsJsonArray("plains");
            int k=(2-Math.abs(x))*(2-Math.abs(z));for(int kind=0;kind<2;kind++){int value=entry.get(kind).getAsInt();
                for(int c=0;c<3;c++)rgb[kind][c]+=k*((value>>(16-8*c))&255);}
        }
        int[] out=new int[2];for(int i=0;i<2;i++)for(int c=0;c<3;c++)out[i]=(out[i]<<8)|(rgb[i][c]/16);return out;
    }
    private static int block(BlockState state,int[] tint){String key=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if(key.equals("water"))return 0x3f76e4;if(key.equals("lava"))return 0xd96415;
        String alias=switch(key){case "grass_block"->"grass_top";case "grass"->"tallgrass";case "honey_block"->"honey_top";case "magma_block"->"magma";
            case "snow"->"snow";case "dirt_path"->"dirt";case "terracotta"->"hardened_clay";case "bricks"->"brick";default->
                key.endsWith("_wool")?"wool_colored_"+key.substring(0,key.length()-5).replace("light_gray","silver"):key;};
        int color=find(alias);if(color<0)color=find(key);
        if(color<0){String sprite=Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state).contents().name().getPath();
            color=find(sprite.substring(sprite.lastIndexOf('/')+1));}
        if(color<0)color=0x9fa6ad;
        int t=switch(key){case "grass","grass_block","short_grass","tall_grass","fern","large_fern"->tint[0];
            case "birch_leaves"->0x80a755;case "spruce_leaves"->0x619961;
            case "oak_leaves","jungle_leaves","acacia_leaves","dark_oak_leaves","mangrove_leaves","vine"->tint[1];default->0xffffff;};
        int out=0;for(int c:new int[]{16,8,0})out|=(((color>>c)&255)*((t>>c)&255)/255)<<c;return out;
    }
    private static final String[] SUFFIX={"","_top","_side","_block","_bottom","_still"};
    private static int find(String n){for(String s:SUFFIX){var value=blocks.get(n+s);if(value!=null)return value.getAsInt();}return -1;}
}

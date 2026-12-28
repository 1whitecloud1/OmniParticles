package com.whitecloud233.modid.omniparticles.qa.oculus;

import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue;
import com.whitecloud233.modid.omniparticles.combat.Mobility;
import com.whitecloud233.modid.omniparticles.combat.MorphResources;
import java.nio.ByteBuffer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.*;
import org.slf4j.LoggerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;

/** Extra opt-in user-pack audit. Compares main target RGB before and
 * immediately after ONE production draw, not different frames, in the actual isolated client.
 * This does not prove that gameplay triggers every vector or that the final composite is identical. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class UserPackProbe {
    public static final boolean ENABLED=Boolean.getBoolean("omniparticles.audit.vectors");
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("OmniPackProbe");
    private static final Map<String,String[]> ROWS=new LinkedHashMap<>();
    private static final Map<String,Integer> COUNTS=new HashMap<>(),MAX=new LinkedHashMap<>();
    private static String active="",measuring="";
    private static int w,h;
    private static ByteBuffer before,after;
    private UserPackProbe(){}

    // The preceding P5 fixture leaves a powder-snow bucket selected. Select an existing
    // empty slot, without deleting any items, after the three reaction captures and
    // before the empty-hand RenderArmEvent assertion. Only the isolated user-pack driver.
    private static int reactionAge;
    @SubscribeEvent public static void prepareEmptyHand(TickEvent.ClientTickEvent event){
        if(!ENABLED||event.phase!=TickEvent.Phase.END||reactionAge>120||
            !Boolean.getBoolean("omniparticles.nativeQa"))return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.getSingleplayerServer()==null||
           !mc.gameDirectory.toPath().toAbsolutePath().normalize().endsWith(java.nio.file.Path.of("run","omni-oculus","omni-qa"))||
           !System.getProperty("omniparticles.qa.phases","").contains("SHADER_P5")||
           com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer.drawnCount(24)==0)return;
        if(++reactionAge!=120||!mc.player.getMainHandItem().is(net.minecraft.world.item.Items.POWDER_SNOW_BUCKET))return;
        var inventory=mc.player.getInventory();
        for(int i=0;i<9;i++)if(inventory.getItem(i).isEmpty()){
            inventory.selected=i;
            LOG.info("OMNI_PACK_ARM_FIXTURE hand=empty slot={} previous=powder_snow_bucket",i);break;
        }
    }

    @SubscribeEvent public static void account(TickEvent.PlayerTickEvent e){
        if(!ENABLED||e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||
            p.tickCount%10!=0||!Mobility.scouting(p))return;
        LOG.info("OMNI_SCOUT_ACCOUNT tick={} legal={} transferring={} mass={}",
            p.tickCount,Mobility.scoutLegal(p),Mobility.scoutTransferring(p),MorphResources.mass(p));
    }

    public static boolean ready(String key,int ageTicks) {
        return !ENABLED||MAX.getOrDefault(key,0)>0||ageTicks>=4;
    }
    public static BedrockFxCue cue(Minecraft mc,UUID owner,int slot,String key,boolean stop) {
        if(ROWS.isEmpty())VECTORS.lines().forEach(l->{String[] words=l.trim().split(" ");ROWS.put(words[0],words);});
        String[] r=Objects.requireNonNull(ROWS.get(key),key);
        int mode=Integer.parseInt(r[1]);float param=Float.parseFloat(r[2]);
        var cam=mc.gameRenderer.getMainCamera();
        var look=cam.getLookVector();var left=cam.getLeftVector();
        double dist=Double.parseDouble(r[3]);
        Vec3 origin=cam.getPosition().add(look.x()*dist,look.y()*dist,look.z()*dist)
            .add(left.x()*dist*.34,.92-Double.parseDouble(r[4])/16.,left.z()*dist*.34);
        active=stop?"":key;
        return new BedrockFxCue(mc.level.dimension().location(),owner,slot,mode,param,origin,
            vec(r,5),vec(r,9),vec(r,13),mc.level.getGameTime(),1,false,stop);
    }
    private static float[] vec(String[] r,int i){
        return new float[]{Float.parseFloat(r[i]),Float.parseFloat(r[i+1]),Float.parseFloat(r[i+2]),Float.parseFloat(r[i+3])};
    }
    private static void read(ByteBuffer b,int fbo) {
        int old=GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        if(old!=fbo)GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,fbo);
        int orig=GL11.glGetInteger(GL11.GL_READ_BUFFER);
        try{
            if(orig!=GL30.GL_COLOR_ATTACHMENT0)GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            b.clear();
            GL11.glReadPixels(0,0,w,h,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);
        }finally{
            if(orig!=GL30.GL_COLOR_ATTACHMENT0)GL11.glReadBuffer(orig);
            if(old!=fbo)GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,old);
        }
    }
    public static void begin(String name){
        if(!ENABLED||!name.startsWith("omniparticles:"))return;
        String key=name.substring(14);
        boolean eye=key.equals("morph_eye");
        if(!eye&&!key.equals(active))return;
        if(FinalColorAudit.visibleFrame()<0)return;
        int seq=COUNTS.merge(key,1,Integer::sum);
        if(eye?(seq!=1&&seq!=8&&seq!=25&&seq!=62&&seq!=95&&seq!=150&&seq!=220&&seq!=300):
            (MAX.getOrDefault(key,0)>0||seq>8))return;
        var target=Minecraft.getInstance().getMainRenderTarget();
        int fbo=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if(fbo!=target.frameBufferId||GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING)!=0||
            GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH)!=0||GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS)!=0||
            GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS)!=0||GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT)>4)return;
        w=target.viewWidth;h=target.viewHeight;
        if(w<1||h<1||w>1920||h>1080)return;
        int bytes=4*w*h;
        if(before==null||before.capacity()<bytes){
            before=ByteBuffer.allocateDirect(bytes);after=ByteBuffer.allocateDirect(bytes);
        }
        read(before,fbo);measuring=key;
    }
    public static void end(String name){
        if(!ENABLED||measuring.isEmpty())return;
        String key=measuring;measuring="";
        int fbo=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if(fbo!=Minecraft.getInstance().getMainRenderTarget().frameBufferId)return;
        read(after,fbo);
        int n=0;
        for(int i=0;i<w*h*4;i+=4)if(((before.getInt(i)^after.getInt(i))&0xffffff00)!=0)n++;
        MAX.merge(key,n,Math::max);
        LOG.info("OMNI_PACK_PIXELS key={} count={} fbo={} draw={}",key,n,fbo,COUNTS.get(key));
    }
    public static void report(){
        if(!ENABLED)return;
        var missing=ROWS.keySet().stream().filter(k->MAX.getOrDefault(k,0)<=0).toList();
        LOG.info("OMNI_PACK_PIXELS_DONE measured={} nonzero={} unresolved={} eyeMax={} controlled=true",
             ROWS.keySet().stream().filter(MAX::containsKey).count(),ROWS.size()-missing.size(),missing,MAX.get("morph_eye"));
    }
    // @2d3 tools/audit_grain_fx (cases,combat_cases,element_cases,reaction_cases,form_cases,organ_cases)
    // and audit_54_variants assignments; wrap and potion_field use source F.wrap and F.uniforms.
    // Each row: name mode param distance centreY A.xyzw B.xyzw C.xyzw label.
    // Production game clock, seed position and elapsed age remain live; labels identify source vectors.
    private static final String VECTORS="""
bedrock_fx_00 0 53 3.5 2 0 0 0 9 0 0 0 0 82350 27144 0 40 shard_mound
bedrock_fx_01 1 53 3.5 12 22 18 -6 0.4 18 4 1 0 211374 0 0 40 homecoming_0.10
bedrock_fx_04 4 0 4.428571428571429 20 -24 10 -6 0 22 34 10 14 328704 2 0 40 rope_slack
bedrock_fx_05 5 0 4.428571428571429 20 -24 10 -6 0 22 34 10 6 328704 2 0 40 rope_break_0.08
bedrock_fx_06 6 0 3.5 0 0 0 0 0 0 0 0 0 1049792 0 0 40 eye
bedrock_fx_07 7 0 6.428571428571429 4 0 0 0 0 30 8 14 1 0 0 0 0 disc_burst_0.08
bedrock_fx_09 9 0 10.714285714285714 0 448876 309447 1048140 1048575 1048575 1048575 1048575 1048575 419750 403480 0 9 scout_marks_0.2
bedrock_fx_11 11 0 3.5 0 1.7777777777777777 0 0 0 0 0 0 0 0 0 0 0 scout_view_idle
bedrock_fx_12 12 0 3.5 11 0.6 1.95 0 0 0 0 0 0 731586 0 0 40 wrap
bedrock_fx_13 13 0 4.571428571428571 8 16 0 0 16 -16 0 0 0 0 0 0 0 storm_link
bedrock_fx_14 14 0 4.571428571428571 8 -16 0 0 16 16 0 0 0 0 0 0 0 seal
bedrock_fx_15 15 0 4.571428571428571 8 -16 0 0 16 16 0 0 0 0 0 0 0 dandelion
bedrock_fx_16 16 17 7.142857142857143 17 6296617 4199592 5247913 4199594 4199463 3150763 3151144 3150632 3151019 3151015 3150634 0 puddle_tint
bedrock_fx_17 17 0 7.142857142857143 30 34.56 2 16336591 8947604 0 0 0 0 0 0 0 0 storm_stage_2
bedrock_fx_18 18 0 5.714285714285714 2 -30 4 2 0 30 0 -4 7771984 -31 9 5 0 decon_beam_0
bedrock_fx_19 19 0 3.5 18 1 29 0 0 0 0 0 0 0 0 0 0 brittle_1
bedrock_fx_20 20 0 3.5 19 14 18 -2 3 0 21 2.5 9013122 6.4 0.2 0 0 orbit_stone
bedrock_fx_21 21 0 4.142857142857143 0 1.45 0.1 0 1 3 9013122 0 7 0 0 0 0 shot_stone
bedrock_fx_22 22 0 5 0 1 0 0 0 16336591 0 6 0 8947604 0 0 0 core_flight
bedrock_fx_24 24 0 10.714285714285714 20 0 0 0 64 1.1 1 5 1 0 8815219 0 0 react_flash_boil_0.20
bedrock_fx_25 25 0 11 28 -44 20 30 64 1.45 0 1 1 7 0 0 0 ternary_0.07
bedrock_fx_26 26 0 3.5 1 1 0 -1 0 4 0.65 0 0 0 0 0 0 halo_steam
bedrock_fx_27 27 0 3.7142857142857144 14 0 0 0 14.4 0 0 0 4 3 0 0 0 alchemy_bloom_fruit
bedrock_fx_28 28 0 7.857142857142857 12 1 0 -0.2 64 0.45 1 0 0 0 0 0 0 entry_human_0.11
bedrock_fx_23_p00 23 0 10.714285714285714 18 56 7771984 0 0 52 18 -10 0 0 0 1 0 shatter_0.08
bedrock_fx_23_p01 23 1 7.857142857142857 14 40 9013122 0 1 0 0 -1 0 0 0 0 0 impact_stone
bedrock_fx_23_p02 23 2 11 0 112 16336591 8947604 0 0 0 0 0 0 0 0 0 nova_0.10
bedrock_fx_23_p03 23 3 6.428571428571429 6 112 16336591 8947604 0 56 10 -8 0 0 0 0 0 absorb_0.30
bedrock_fx_23_p04 23 4 11 8 92 0 0 0 0 0 0 0 0 0 0 0 antigrav_0.20
bedrock_fx_23_p05 23 5 9.285714285714286 28 57.6 6279423 2 0 0 0 0 0 0 0 0 0 swell_grow_0.25
bedrock_fx_23_p06 23 6 8.571428571428571 22 57.6 9013122 220 0 0 0 -1 0 0 0 0 0 swell_shed_0.12
bedrock_fx_23_p07 23 7 11 55 224 16336591 8947604 102 0 0 0 0 0 0 0 0 purge_0.14
bedrock_fx_23_p08 23 8 3.5 10 0 7443781 0 0 18 18 -6 0 0 0 0 0 lift_0.08
bedrock_fx_23_p09 23 9 3.5 2 0 9013122 3 0.2 -18 4 2 0 0 0 0 0 devour_0.12
bedrock_fx_23_p10 23 10 4 0 0 9013122 0 1 1 0 0 0 0 0 0 0 muzzle
bedrock_fx_30 30 0 5 0 24 1 0 0 5219583 0 0 0 0 0 0 0 potion_circle
bedrock_fx_31_p00_03 31 0 3.7142857142857144 12 24 6 -12 12174028 8 22 5 0 0 0 0 0 form_absorb_0.20
bedrock_fx_31_p04_10 31 4 8 4 0 0 -96 0 0 0 0 0 0 0 0 0 form_dash_0.09
bedrock_fx_31_p11_14 31 11 5.714285714285714 3 8 6 -70 0 0 0 0 0 0 0 0 0 form_hook_0.08
bedrock_fx_31_p15_17 31 15 5 5 0 0 -1 0.9 7 1 0 0 0 0 0 0 form_roll_0.60
bedrock_fx_31_p18_21 31 18 7.142857142857143 8 40 0 0 0 0 0 0 0 0 0 0 0 form_spray_0.20
bedrock_fx_31_p22_23 31 22 3.857142857142857 10 0 0 1 0 7 14 0 0 0 0 0 0 form_parry_0.06
bedrock_fx_31_p24_25 31 24 4.714285714285714 16 0 0 -1 0 4.8 28.8 0 0 0 0 0 0 form_ambush_0.08
bedrock_fx_31_p26 31 26 11 8 80 0 0 0 0 0 0 0 0 0 -1 0 form_worker_pure_0.07
bedrock_fx_32_p00 32 0 11 10 0 0 0 0 0 0.1 -1 124 25 0 0 0 organ_steam_feather
bedrock_fx_32_p01 32 1 11 10 0 0.1 -1 72 12 14 -66 0 25 0 0 0 organ_steam_wing_gust
bedrock_fx_32_p02 32 2 11 10 0 0 0 0 32 3 0 25 0 0 0 0 organ_steam_prism
bedrock_fx_32_p03 32 3 11 10 64 6 0 25 3 4 0 0 0 0 0 0 organ_steam_halo_ring
bedrock_fx_32_p04 32 4 11 10 12 14 -66 0 6 25 0 0 0 0 0 0 organ_steam_halo_beam
bedrock_fx_32_p05 32 5 11 10 0 0.1 -1 80 12 14 -66 0 25 0 0 0 organ_steam_claw_slash
bedrock_fx_32_p06 32 6 11 10 0 0.1 -1 88 0 25 0 0 0 0 0 0 organ_steam_claw_slam
bedrock_fx_32_p07 32 7 11 10 0 0.1 -1 72 1 2 3 25 0 0 0 0 organ_steam_claw_spikes
bedrock_fx_32_p08 32 8 11 0 0 0 -1 84 176 192 224 272 240 224 192 49536 wing_rain_sweep
""";
}

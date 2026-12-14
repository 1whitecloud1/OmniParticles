package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.qa.oculus.FinalColorAudit;
import com.whitecloud233.modid.omniparticles.qa.oculus.UserPackProbe;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxCue;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxRenderer;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** Technical lane coverage, not proof that 52 abilities were activated, nor that
 * a discrete telegraph shape matches Bedrock. Uses the registered production
 * programs and real AFTER_PARTICLES VBO draw. One harmless client-only cue at
 * a time, no packet/commands or gameplay change. Runs after natural cases. */
public final class OculusLaneSteps {
    private static final UUID PROBE=UUID.fromString("9cbde826-9bed-40de-a27d-a9c3dc8c5466");
    private static final int SLOT=65420;
    private static final List<Lane> lanes=new ArrayList<>();
    private static final List<String> missed=new ArrayList<>();
    private static int index,since;
    private static boolean done,issued;
    private static CameraType old;
    private record Lane(int mode,int parameter,String shader){}
    private OculusLaneSteps(){}
    public static void step(Minecraft mc,int tick) throws java.io.IOException {
        if(tick==0){
            if(!mc.gameDirectory.toPath().toAbsolutePath().normalize().endsWith(java.nio.file.Path.of("run","omni-oculus","omni-qa")))
                throw new IllegalStateException("Oculus diagnostic requires its own opt-in QA profile");
            FinalColorAudit.requireProfile(mc);
            old=mc.options.getCameraType();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            done=issued=false;index=0;lanes.clear();missed.clear();
            var id=ResourceLocation.fromNamespaceAndPath("omniparticles","shaders/core/bedrock_fx.programs");
            try(var r=mc.getResourceManager().getResourceOrThrow(id).openAsReader()){
                String line;while((line=r.readLine())!=null){line=line.strip();if(line.isBlank()||line.startsWith("#"))continue;
                    String[] c=line.split("\\s+");int m=Integer.parseInt(c[0]),lo=Integer.parseInt(c[1]),hi=Integer.parseInt(c[2]);
                    int param=lo<0?(m==0||m==1?80:m==7?2:0):lo;
                    String base=String.format(Locale.ROOT,"bedrock_fx_%02d",m);
                    String shader=lo<0?base:base+String.format(Locale.ROOT,lo==hi?"_p%02d":"_p%02d_%02d",lo,hi);
                    lanes.add(new Lane(m,param,shader));}}
        }
        if(done || tick<2)return;
        if(issued){
            Lane l=lanes.get(index);
            if((FinalColorAudit.sawLane(l.shader) && UserPackProbe.ready(l.shader,tick-since)) || tick-since>=12 || tick>=226){
                if(!FinalColorAudit.sawLane(l.shader))missed.add(l.shader);
                BedrockFxRenderer.accept(cue(mc,l,true));FinalColorAudit.controlledLane("");issued=false;index++;
            }else return;
        }
        if(index>=lanes.size()||tick>=226){
            while(index<lanes.size()){missed.add(lanes.get(index++).shader);}
            FinalColorAudit.finishSweep();mc.options.setCameraType(old);done=true;
            UserPackProbe.report();
            LoggerFactory.getLogger("OmniOculusAudit").info("OMNI_OCULUS_CONTROLLED_LANES reached={}/{} missed={} technicalOnly=true",
                    lanes.size()-missed.size(),lanes.size(),missed);return;
        }
        Lane l=lanes.get(index);
        FinalColorAudit.controlledLane(l.shader);
        BedrockFxRenderer.accept(cue(mc,l,false));since=tick;issued=true;
    }
    private static BedrockFxCue cue(Minecraft mc,Lane l,boolean stop){
        if(UserPackProbe.ENABLED)return UserPackProbe.cue(mc,PROBE,SLOT,l.shader,stop);
        // Finite fixture words, not authored preconditions. Most world-space
        // geometry is placed behind the camera to keep the sweep's GPU cost low.
        Vec3 origin=mc.player.getEyePosition().subtract(mc.player.getLookAngle().scale(7));
        return new BedrockFxCue(mc.level.dimension().location(),PROBE,SLOT,l.mode,l.parameter,origin,
                new float[]{0,1,0,1},new float[]{0,1,0,1},new float[]{2048,0,1,0},mc.level.getGameTime(),1,false,stop);
    }
}

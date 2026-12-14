package com.whitecloud233.modid.omniparticles.qa.oculus;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Read the actual GL write state immediately before the actual draw. Separately
 * collect final-target A/B/B/A frames. A=normal, B=only the selected visible
 * custom program skipped; vanilla entities, UI, other effects and shadow map
 * are untouched. This distinguishes failed color writes from an untriggered
 * effect or a background pixel difference. Named opt-in userdev sources only. */
@EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class FinalColorAudit {
    private static final Logger LOG=LoggerFactory.getLogger("OmniOculusAudit");
    private static final String PROFILE=System.getProperty("omniparticles.audit.profile","");
    private static final Map<String,Integer> seen=new LinkedHashMap<>(), tries=new HashMap<>(), totals=new HashMap<>();
    private static final Map<String,Long> patterns=new LinkedHashMap<>();
    private static final LinkedHashSet<String> completed=new LinkedHashSet<>();
    private static boolean ready, disabled, inFrame, inWorld;
    private static RuntimeException profileFailure;
    private static int frame,maxBuffers,attempted,stage,sets;
    private static String activeKey, candidate;
    private static Method shadowMethod; private static Object api;
    private static Path output;
    private static NativeImage[] images=new NativeImage[4];
    private static Vec3 eye; private static float yaw,pitch;
    private static String controlledLane="";
    private static final Set<String> visitedLanes=new HashSet<>();
    public static void controlledLane(String lane){controlledLane=lane;}
    public static boolean sawLane(String lane){return visitedLanes.contains(lane);}
    public static void finishSweep(){controlledLane="";summary();}
    public static int visibleFrame() {return inFrame && !shadow()?frame:-1;}
    private FinalColorAudit(){}

    private static boolean shadow() {
        try {return (boolean)shadowMethod.invoke(api);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException("Cannot classify shadow pass",ex);}
    }
    private static boolean prepare(Minecraft mc) {
        String world=mc.getSingleplayerServer().getWorldData().getLevelName();
        Path dir=mc.gameDirectory.toPath().toAbsolutePath().normalize();
        if(!dir.endsWith(Path.of("run","omni-oculus","omni-qa")) || !world.matches("omni-native-[0-9]+")) return false;
        try {
            var mt=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api=mt.getMethod("getInstance").invoke(null);shadowMethod=mt.getMethod("isRenderingShadowPass");
            boolean enabled=(boolean)mt.getMethod("isShaderPackInUse").invoke(api);
            Object name=Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName").invoke(null);
            String wanted=System.getProperty("omniparticles.audit.pack");
            String utf8Name=System.getProperty("omniparticles.audit.packUtf8");
            if(utf8Name!=null)wanted=new String(Base64.getDecoder().decode(utf8Name),java.nio.charset.StandardCharsets.UTF_8);
            String iris=ModList.get().getModContainerById("iris")
                    .orElseThrow(()->new IllegalStateException("Iris is required for this opt-in audit")).getModInfo().getVersion().toString();
            String sodium=ModList.get().getModContainerById("sodium")
                    .orElseThrow(()->new IllegalStateException("Sodium is required for this opt-in audit")).getModInfo().getVersion().toString();
            if(wanted==null || wanted.isBlank() || ("off".equals(wanted)?enabled:(!enabled||!wanted.equals(name))))
                throw new IllegalStateException("wrong loaded configuration: iris="+iris+" sodium="+sodium+
                        " active="+enabled+" name="+name+" wanted="+wanted);
            output=dir.resolve("oculus-audit").resolve(PROFILE).resolve(world);
            Files.createDirectories(output);
            String env="OMNI_OCULUS_CONFIRMED profile="+PROFILE+" world="+world+" active="+enabled+" pack="+name+" iris="+iris+" sodium="+sodium;
            Files.writeString(output.resolve("environment.txt"),env+'\n');LOG.info(env);
            maxBuffers=Math.min(16,GL11.glGetInteger(GL20.GL_MAX_DRAW_BUFFERS));
            return true;
        }catch(ReflectiveOperationException|IOException|LinkageError|RuntimeException e){
            disabled=true;profileFailure=new IllegalStateException("Iris QA configuration unavailable",e);
            LOG.error("OMNI_OCULUS_INVALID",e);return false;
        }
    }
    /** A diagnostic cannot silently pass with the wrong or missing optional mods. */
    public static void requireProfile(Minecraft mc) {
        if (ready) return;
        if (PROFILE.isBlank()) throw new IllegalStateException("Iris QA profile missing");
        if (disabled || !prepare(mc)) {
            if (profileFailure != null) throw profileFailure;
            throw new IllegalStateException("Iris QA requires the isolated integrated world");
        }
        ready=true;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void beginFrame(RenderFrameEvent.Pre event){
        if(disabled || PROFILE.isEmpty())return;
        var mc=Minecraft.getInstance();
        inFrame=false;
        boolean game=mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null;
        if(!game){if(inWorld){summary();inWorld=false;}return;}
        if(!ready&&!prepare(mc))return;
        ready=true;inWorld=true;
        if(mc.screen!=null||mc.getOverlay()!=null){abandon();return;}
        inFrame=true;frame++;candidate=null;attempted=0;
        if(frame%600==0)summary();
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void endFrame(RenderFrameEvent.Post event){
        if(inFrame)try{end(Minecraft.getInstance());}finally{inFrame=false;}
    }

    private static String key(ShaderInstance shader) {
        if(!inFrame||shader==null)return null;
        String n=shader.getName();
        if(!n.startsWith("omniparticles:"))return null;
        n=n.substring(n.indexOf(':')+1);
        if(n.equals(controlledLane))n="controlled_"+n;
        // Separate camouflage, the decoy figure, and the owner's active decoy mesh.
        if(n.equals("disguise_body")){var u=shader.getUniform("Detail");
            if(u!=null&&u.getFloatBuffer()!=null)n+="_skill"+Math.round(u.getFloatBuffer().get(0));}
        return n+'_'+(Minecraft.getInstance().options.getCameraType().isFirstPerson()?"first":"third");
    }
    private static boolean pairEligible(String k){
        if(k.startsWith("controlled_"))return false; // state probe only, not gameplay screenshots
        if(completed.contains(k)||tries.getOrDefault(k,0)>=4||sets>=28)return false;
        if(!k.startsWith("bedrock_fx_"))return true;
        // Keep final-target image sets bounded. GL write-state sampling remains on for every lane.
        return k.matches("bedrock_fx_(00|04|07|12|18|23_p00|31_p04_10|32_p00)_(first|third)");
    }
    public static boolean suppressCounterfactual(ShaderInstance shader){
        String k=key(shader);if(k==null)return false;
        if(shadow())return false;
        int n=seen.merge(k,1,Integer::sum);
        if(k.equals(activeKey)){attempted++;return stage==1||stage==2;}
        if(activeKey==null&&candidate==null&&pairEligible(k)&&n>=5)candidate=k;
        return false;
    }
    public static void atRealDraw(ShaderInstance shader){
        String key=key(shader);if(key==null)return;
        boolean isShadow=shadow();String id=key+":"+isShadow;
        if(!isShadow && key.startsWith("controlled_"))visitedLanes.add(controlledLane);
        int n=totals.merge(id,1,Integer::sum);
        if(n>8 && n%31!=0 && !key.equals(activeKey))return;
        boolean rgb0=false,any=false,alpha=false;
        try(MemoryStack stack=MemoryStack.stackPush()){
            ByteBuffer masks=stack.malloc(4);
            for(int i=0;i<maxBuffers;i++){
                int draw=GL11.glGetInteger(GL20.GL_DRAW_BUFFER0+i);if(draw==GL11.GL_NONE)continue;
                GL30.glGetBooleani_v(GL11.GL_COLOR_WRITEMASK,i,masks);
                boolean rgb=masks.get(0)!=0||masks.get(1)!=0||masks.get(2)!=0;
                if(i==0)rgb0=rgb;any|=rgb;alpha|=masks.get(3)!=0;
            }
        }
        int fbo=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING), program=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean depth=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK),discard=GL11.glIsEnabled(GL30.GL_RASTERIZER_DISCARD);
        String row=key+" shadow="+isShadow+" rgb0="+rgb0+" anyRgb="+any+" alpha="+alpha+" depth="+depth+
                " discard="+discard+" ownProgram="+(program==shader.getId())+" fbo="+fbo;
        long count=patterns.merge(row,1L,Long::sum);
        if(count==1)LOG.info("OMNI_OCULUS_DRAW profile={} {} frame={}",PROFILE,row,frame);
    }
    private static void end(Minecraft mc){
        var cam=mc.gameRenderer.getMainCamera();
        if(activeKey!=null){
            if(attempted==0 || eye.distanceToSqr(cam.getPosition())>.04 ||
                  Math.abs(Mth.wrapDegrees(cam.getYRot()-yaw))>3 || Math.abs(cam.getXRot()-pitch)>3){abandon();return;}
            images[stage]=Screenshot.takeScreenshot(mc.getMainRenderTarget());
            stage++;
            if(stage==4){
                final String key=activeKey;final NativeImage[] saved=images;final Path dir=output;
                final int serial=frame;
                images=new NativeImage[4];completed.add(key);sets++;stage=0;activeKey=null;
                Util.ioPool().execute(()->{
                    try{String[] tags={"real0","mute1","mute2","real3"};
                        for(int i=0;i<4;i++)saved[i].writeToFile(dir.resolve(key+"-"+tags[i]+".png"));
                        LOG.info("OMNI_OCULUS_PAIR profile={} kind={} frame={} directory={}",PROFILE,key,serial,dir);
                    }catch(IOException|RuntimeException ex){LOG.error("OMNI_OCULUS_PAIR_WRITE_FAILED {}",key,ex);}
                    finally{for(NativeImage img:saved)if(img!=null)img.close();}
                });
            }
        }else if(candidate!=null){
            activeKey=candidate;tries.merge(activeKey,1,Integer::sum);stage=0;eye=cam.getPosition();yaw=cam.getYRot();pitch=cam.getXRot();
        }
    }
    private static void abandon(){if(activeKey==null)return;for(var im:images)if(im!=null)im.close();images=new NativeImage[4];activeKey=null;stage=0;}
    @SubscribeEvent
    public static void exiting(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e){if(ready){abandon();summary();}}
    private static void summary(){
        if(output==null)return;
        var out=new StringBuilder("profile="+PROFILE+" frame="+frame+"\n");patterns.forEach((k,v)->out.append(k).append(" samples=").append(v).append('\n'));
        try{Files.writeString(output.resolve("write-states.txt"),out.toString());}catch(IOException e){LOG.error("OMNI_OCULUS_LOG_FAILED",e);}
        LOG.info("OMNI_OCULUS_PROGRESS {} frame={} sampledStates={} completePairs={}",PROFILE,frame,patterns.size(),completed);
    }
}

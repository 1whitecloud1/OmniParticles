package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.combat.CombatLook.Payload;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

/** Original persistent external parts, separate from all detached mode-32 proxy effects.
 * World/body pass is owned by CombatAppearance; owner first-person quads have their own late world pass. */
@net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class AttachedOrganRenderer {
    private static final String[] NAMES={"wings","halo","claw"};
    private static final ShaderInstance[] PROGRAMS=new ShaderInstance[3];
    private static final ResourceLocation DESIGN=ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID,"textures/grains/bedrock_functions.png"),
        ATLAS=ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID,"textures/grains/bedrock_atlas.png");
    private static final Map<AbstractClientPlayer,AttachmentPose> POSES=new WeakHashMap<>();
    private static final int[][] SAMPLES={{-1,-1,-1},{-1,-1,-1}};
    private static final long[][] DRAWS=new long[2][3];
    private static final boolean[][] ASK=new boolean[2][3];
    private static int lastMask,lastGrowth;
    private AttachedOrganRenderer(){}
    public static boolean ready(int lane){return lane>=0&&lane<3&&PROGRAMS[lane]!=null;}
    public static long draws(boolean eyes,int lane){return DRAWS[eyes?1:0][lane];}
    public static int samples(boolean eyes,int lane){return SAMPLES[eyes?1:0][lane];}
    public static int mask(){return lastMask;}
    public static int growth(){return lastGrowth;}
    /** The body may be drawn before either accessory pass. Recompute from the common
     * clock and current confirmed state, never from the previous accessory draw. */
    static int bodyLoans(AbstractClientPlayer p,Payload state,float partial) {
        var pose=track(p,state,partial);
        int word=pose==null?0:pose.growth();
        for(int lane=0;lane<3;lane++)if(!ready(lane))word&=~(63<<(6*lane));
        return word;
    }

    private static AttachmentPose track(AbstractClientPlayer p,Payload state,float partial) {
        var pose=POSES.get(p);
        if(pose!=null&&!pose.sameLife(p)){POSES.remove(p);pose=null;}
        if(pose==null){
            if(state==null||!state.wingOn()&&!state.haloOn()&&!state.clawOn())return null;
            pose=new AttachmentPose(p);POSES.put(p,pose);
        }
        pose.observe(state,p,partial);
        return pose;
    }
    public static void probe(boolean eyes,int lane){if(Boolean.getBoolean("omniparticles.nativeQa")){ASK[eyes?1:0][lane]=true;SAMPLES[eyes?1:0][lane]=-1;}}

    @net.neoforged.fml.common.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent public static void shaders(RegisterShadersEvent e){
            java.util.Arrays.fill(PROGRAMS,null);
            if(e.getResourceProvider().getResource(DESIGN).isEmpty()||e.getResourceProvider().getResource(ATLAS).isEmpty()){
                LogUtils.getLogger().error("OMNI_ATTACHED_PROGRAM missing authored organ data textures");return;
            }
            for(int i=0;i<3;i++){final int lane=i;
                try{
                    var program=new ShaderInstance(e.getResourceProvider(),ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID,"attached_"+NAMES[i]),DefaultVertexFormat.POSITION_TEX);
                    e.registerShader(program,s->{if(GL20.glGetProgrami(s.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE)PROGRAMS[lane]=s;
                        LogUtils.getLogger().info("OMNI_ATTACHED_PROGRAM organ={} linked={}",NAMES[lane],ready(lane));});
                }catch(java.io.IOException|RuntimeException ex){LogUtils.getLogger().error("OMNI_ATTACHED_PROGRAM failed: "+NAMES[lane],ex);}
            }
        }
    }
    static void snapshot(AbstractClientPlayer p,Payload state){
        track(p,state,0f);
    }
    static int world(RenderPlayerEvent.Pre event,Payload state) {
        if(!(event.getEntity() instanceof AbstractClientPlayer p)||p.isInvisible()||p.isSpectator())return 0;
        var view=ActorView.fromEntityPose(event.getPoseStack().last().pose());
        return draw(p,state,false,event.getPartialTick(),view,RenderSystem.getProjectionMatrix(),event.getPackedLight());
    }
    @SubscribeEvent public static void first(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||p.isInvisible()||p.isSpectator()||!p.isAlive()||!mc.options.getCameraType().isFirstPerson()
            ||event.getCamera().getEntity()!=p||mc.options.hideGui||mc.screen!=null)return;
        var block=p.blockPosition();
        int light=net.minecraft.client.renderer.LevelRenderer.getLightColor(p.level(),block);
        draw(p,CombatAppearance.look(p),true,event.getPartialTick().getGameTimeDeltaPartialTick(false),new Matrix4f(),event.getProjectionMatrix(),light);
    }
    private static int draw(AbstractClientPlayer p,Payload state,boolean eyes,float pt,Matrix4f modelView,Matrix4f proj,int light){
        var base=ClientMorphs.current(p);
        if(base.nativeBody()||!p.isAlive()){POSES.remove(p);return 0;}
        double now=(p.level().getGameTime()+pt)*1.5;
        var track=track(p,state,pt);
        if(track==null)return 0;
        int loanWord=track.growth();
        float size=Forms.effectiveScale(p,base);
        var visual=size==base.scale()?base:new MorphState(base.form(),size,base.style(),base.since());
        var profile=BodyCoatProfiles.resolve(p,visual,pt);
        float yaw=profile==null?Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot):profile.yaw();
        float[][] u=track.sample(p,visual,pt,now,yaw,eyes,Config.FIRST_PERSON_RIM.get(),loanWord);
        int active=track.mask();
        if(p==Minecraft.getInstance().player){lastMask=active;lastGrowth=loanWord;}
        if(active==0){POSES.remove(p);return 0;}
        int lanes=active;
        for(int i=0;i<3;i++)if(!ready(i))lanes&=~(1<<i);
        if(lanes==0)return 0;
        var mc=Minecraft.getInstance();var view=new Matrix4f(modelView).mul(BodyCoatGeometry.modelFromRaw(yaw));
        var vp=new Matrix4f(proj).mul(view);
        var projection=new Matrix4f(proj);
        var fog=BodyFxFrame.fog();
        int drawLanes=lanes;
        Runnable paint=() -> {
            var drawState=WorldDrawState.capture(true,0,1,2,3);
            try{
                mc.gameRenderer.lightTexture().turnOnLightLayer();
                RenderSystem.setShaderTexture(3,RenderSystem.getShaderTexture(2));
                RenderSystem.setShaderTexture(0,mc.getTextureManager().getTexture(ATLAS).getId());
                RenderSystem.setShaderTexture(1,mc.getTextureManager().getTexture(BodyMaterial.skin(p)).getId());
                RenderSystem.setShaderTexture(2,mc.getTextureManager().getTexture(DESIGN).getId());
                RenderSystem.enableBlend();RenderSystem.disableCull();RenderSystem.depthMask(!eyes);
                if(eyes)RenderSystem.disableDepthTest();else{RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);}
                // Meshes use global decoded IDs, but their draw ranges do not overlap.
                int k=eyes?1:0;boolean qa=Boolean.getBoolean("omniparticles.nativeQa")&&p==mc.player;
                for(int i=0;i<3;i++)if((drawLanes&(1<<i))!=0){
                    var mesh=AttachmentGeometry.mesh(i);mesh.bind();
                    ShaderInstance s=PROGRAMS[i];
                    for(int a=0;a<4;a++)s.safeGetUniform("EXTRA_ACTOR_UNIFORM"+(a+1)).set(u[a]);
                    s.safeGetUniform("WORLDVIEWPROJ").set(vp);s.safeGetUniform("PROJ").set(projection);
                    s.safeGetUniform("OrganLightUv").set((float)LightTexture.block(light),(float)LightTexture.sky(light));
                    s.safeGetUniform("OrganFogDistance").set(fog.start(),fog.end());
                    s.safeGetUniform("OrganFog").set(fog.color());
                    boolean query=qa&&ASK[k][i]&&GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)==0;
                    int id=0;if(query){id=GL15.glGenQueries();GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,id);}
                    try{mesh.drawWithShader(view,projection,s);}finally{if(query){GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);
                        SAMPLES[k][i]=GL15.glGetQueryObjecti(id,GL15.GL_QUERY_RESULT);GL15.glDeleteQueries(id);ASK[k][i]=false;}}
                    if(qa)DRAWS[k][i]++;
                }
            }finally{
                drawState.close();
            }
        };
        if(eyes)paint.run();else BodyFxFrame.world(paint);
        return lanes;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){POSES.clear();lastMask=lastGrowth=0;
        for(int i=0;i<2;i++){java.util.Arrays.fill(ASK[i],false);java.util.Arrays.fill(SAMPLES[i],-1);java.util.Arrays.fill(DRAWS[i],0);}}
}

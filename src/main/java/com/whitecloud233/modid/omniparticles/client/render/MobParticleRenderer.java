package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.ParticleUvMesh;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene;
import com.whitecloud233.modid.omniparticles.client.render.external.ExternalMobParticles;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene.Row;
import com.whitecloud233.modid.omniparticles.combat.MobParticleBudget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import java.util.*;
import static com.whitecloud233.modid.omniparticles.combat.MobParticleScene.*;

/** Local render-only takeover. No entity removal, persistent hide flags, force-loading,
 * per-grain tick/packet, or edits to the victim's material, AI, equipment, hurt box or health. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class MobParticleRenderer {
    private static final ResourceLocation PROGRAM=ResourceLocation.fromNamespaceAndPath("omniparticles","mob_particle");
    private static final ResourceLocation CELLS=ResourceLocation.fromNamespaceAndPath("omniparticles","textures/grains/bedrock_mob_cells.png");
    private static final ResourceLocation FUNCTIONS=ResourceLocation.fromNamespaceAndPath("omniparticles","textures/grains/bedrock_functions.png");
    private static final Map<UUID,Row> ROWS=new LinkedHashMap<>();
    private static final Map<UUID,MobParticleFrames.Track> TRACKS=new HashMap<>();
    private static final Map<UUID,Probe> PROBES=new HashMap<>();
    private static final Set<UUID> REQUESTS=new HashSet<>();
    private static final boolean QA=Boolean.getBoolean("omniparticles.nativeQa");
    private static ClientLevel level;
    private static long stamp=-1;private static int arrival;
    private static ShaderInstance shader;private static VertexBuffer mesh;
    private static boolean assets;private static int cellsId=-1,rigId=-1,checkedAt=Integer.MIN_VALUE;
    private MobParticleRenderer(){}
    public record Probe(int mode,int tile,float speed,int pose,float impact,float collapse,float gather,
                        long draws,int samples,boolean replaced){}
    public static Probe probe(UUID victim){return PROBES.get(victim);}
    public static void requestProbe(UUID victim){if(QA&&victim!=null)REQUESTS.add(victim);}
    private static int clock(){var p=Minecraft.getInstance().player;return p==null?0:p.tickCount;}
    private static double time(float pt){return stamp+Math.max(0,clock()-arrival+pt);}
    public static double sceneTime(float partial){return time(partial);}
    public static Row externalRow(LivingEntity mob){
        if(ROWS.isEmpty()||mob.isInvisible()||mob.level()!=level||!active(mob.getUUID()))return null;
        var r=ROWS.get(mob.getUUID());return r.tile()<0&&r.actor()==mob.getId()?r:null;
    }
    public static boolean active(UUID id){
        if(id==null||level==null||level!=Minecraft.getInstance().level||clock()-arrival>36)return false;
        var r=ROWS.get(id);double now=time(0);
        return r!=null&&now<r.until()&&(r.mode()!=LOOSE||(now-r.hit())*1.5<14);
    }
    public static void accept(MobParticleScene.Snapshot msg){
        var l=Minecraft.getInstance().level;
        if(l==null||!l.dimension().location().equals(msg.dimension()))return;
        if(l!=level){reset();level=l;}
        if(msg.tick()<=stamp)return;
        stamp=msg.tick();arrival=clock();
        MobParticleBudget.refill(ROWS,msg.rows(),Row::victim,r->{
            if(r.until()<=stamp)return false;
            if(r.mode()==LIVE||r.mode()==LOOSE){
                var entity=l.getEntity(r.actor());
                // A tracking packet can trail the scene packet: reserve its row, but never
                // take over another ID. Already invisible targets do not consume slots.
                if(entity!=null&&(!entity.getUUID().equals(r.victim())||entity.isInvisible()))return false;
            }
            return true;
        });
        ExternalMobParticles.retain(ROWS.keySet());
        TRACKS.keySet().retainAll(ROWS.keySet());
        if(QA)for(var entry:PROBES.entrySet())if(!ROWS.containsKey(entry.getKey())){
            var p=entry.getValue();entry.setValue(new Probe(0,p.tile,0,0,1,0,0,p.draws,0,false));
        }
    }
    private static void reset(){level=null;stamp=-1;ROWS.clear();TRACKS.clear();PROBES.clear();REQUESTS.clear();ExternalMobParticles.reset();}
    @SubscribeEvent public static void onMobWorldLogout(ClientPlayerNetworkEvent.LoggingOut e){reset();}
    @net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
    public static final class MobParticleProgramRegistration {
        @SubscribeEvent public static void registerVictimParticleProgram(RegisterShadersEvent event){
            shader=null;assets=false;cellsId=rigId=-1;checkedAt=Integer.MIN_VALUE;
            ExternalMobParticles.reload();
            try{
                var program=new ShaderInstance(event.getResourceProvider(),PROGRAM,DefaultVertexFormat.POSITION_TEX);
                event.registerShader(program,s->{
                    if(GL20.glGetProgrami(s.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE)shader=s;
                    LogUtils.getLogger().info("OMNI_MOB_PROGRAM linked={} cells=1728 carrier=864",shader!=null);
                });
            }catch(java.io.IOException|RuntimeException ex){LogUtils.getLogger().error("Cannot bind victim particle shader; using original mob",ex);}
        }
    }
    private static boolean ready(){
        if(shader==null)return false;
        var tex=Minecraft.getInstance().getTextureManager();
        var cells=tex.getTexture(CELLS);var functions=tex.getTexture(FUNCTIONS);
        int ci=cells.getId(),fi=functions.getId();
        int now=clock();
        if(ci==cellsId&&fi==rigId&&(assets||(now>=checkedAt&&now-checkedAt<10)))return assets;
        checkedAt=now; // a streamed atlas can fill an existing GL name after its first lookup
        int previous=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try{
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(ci);
            boolean c=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH)==2048&&
                      GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT)==512;
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(fi);
            assets=c&&GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH)==2048&&
                      GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT)==2048;
        }finally{com.mojang.blaze3d.platform.GlStateManager._bindTexture(previous);}
        cellsId=ci;rigId=fi;
        return assets;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drawVictimBeforeNative(RenderLivingEvent.Pre<?,?> e){
        if(drawLiving(e.getEntity(),e.getPoseStack(),e.getPartialTick(),e.getPackedLight()))e.setCanceled(true);
    }
    /** Dragon's renderer does not extend LivingEntityRenderer. Its explicit mixin uses the
     * exact same read-only path; unsupported renderers or missing assets always remain live. */
    public static boolean drawLiving(LivingEntity mob,PoseStack pose,float partial,int light){
        if(ROWS.isEmpty()||mob.isInvisible()||mob.level()!=level||!active(mob.getUUID()))return false;
        Row r=ROWS.get(mob.getUUID());if(r.actor()!=mob.getId()||BodyFxFrame.shadowPass())return false;
        if(r.tile()<0){ExternalMobParticles.begin(mob,pose);return false;} // never cancel native pose setup or auxiliary layers
        if(!ready())return false;
        if(r.mode()==PILE||r.mode()==GATHER)return true; // authored native corpse has a world-space pile below
        float yaw=Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot);
        return submit(r,mob,mob.getPosition(partial),yaw,partial,light,
                      ActorView.fromEntityPose(pose.last().pose()),true);
    }
    @SubscribeEvent public static void drawVictimWorldDebris(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||BodyFxFrame.shadowPass())return;
        try{
            if(ROWS.isEmpty()||level!=Minecraft.getInstance().level)return;
            float pt=e.getPartialTick().getGameTimeDeltaPartialTick(false);Vec3 eye=e.getCamera().getPosition();
            for(var r:ROWS.values()){
                if(!active(r.victim())||ExternalMobParticles.alreadyDrawn(r.victim()))continue;
                boolean fallen=r.mode()==PILE||r.mode()==GATHER;if(!fallen&&r.tile()>=0)continue;
                LivingEntity a=level.getEntity(r.actor()) instanceof LivingEntity mob&&mob.getUUID().equals(r.victim())?mob:null;
                if(!fallen&&(a==null||a.isInvisible()))continue;
                Vec3 pos=fallen?r.pos():a.getPosition(pt);float yaw=fallen?r.yaw():Mth.rotLerp(pt,a.yBodyRotO,a.yBodyRot);
                int light=LevelRenderer.getLightColor(level,BlockPos.containing(pos.add(0,.3,0)));
                // Native buffers inherit RenderSystem's camera view. Authored meshes take it explicitly.
                var origin=new PoseStack();origin.translate(pos.x-eye.x,pos.y-eye.y,pos.z-eye.z);
                if(fallen&&r.tile()<0&&ExternalMobParticles.drawFallen(r,origin,light,pt))continue;
                if(ready())submit(r,a,pos,yaw,pt,light,
                    new Matrix4f(e.getModelViewMatrix()).mul(origin.last().pose()),fallen&&r.tile()>=0);
            }
        }finally{ExternalMobParticles.finishFrame();}
    }
    public static void drawPractice(RenderLevelStageEvent event, Row row, double tick) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ready() || BodyFxFrame.shadowPass() || tick>=row.until()) return;
        var pos = row.pos();
        var at = BlockPos.containing(pos.add(0,.3,0));
        if (!mc.level.hasChunkAt(at)) return;
        var eye = event.getCamera().getPosition();
        var matrix = new Matrix4f(event.getPoseStack().last().pose()).translate((float)(pos.x-eye.x),(float)(pos.y-eye.y),(float)(pos.z-eye.z));
        var frame = MobParticleFrames.frame(row,null,new MobParticleFrames.Track(),pos,row.yaw(),tick,
                event.getPartialTick().getGameTimeDeltaPartialTick(false),mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).add(0,1.15,0));
        renderFrame(row,frame,row.yaw(),LevelRenderer.getLightColor(mc.level,at),matrix,false);
    }
    private static boolean submit(Row r,LivingEntity a,Vec3 pos,float yaw,float pt,int light,Matrix4f origin,boolean replaced){
        var owner=level.getPlayerByUUID(r.owner());Vec3 chest=owner==null?null:owner.getPosition(pt).add(0,1.15,0);
        var frame=MobParticleFrames.frame(r,a,TRACKS.computeIfAbsent(r.victim(),k->new MobParticleFrames.Track()),pos,yaw,time(pt),pt,chest);
        return renderFrame(r,frame,yaw,light,origin,replaced);
    }
    private static boolean renderFrame(Row r, MobParticleFrames.Frame frame, float yaw, int light, Matrix4f origin, boolean replaced) {
        var view=origin.mul(BodyCoatGeometry.modelFromRaw(yaw));var proj=new Matrix4f(RenderSystem.getProjectionMatrix());
        var fog=BodyFxFrame.fog();
        BodyFxFrame.world(() -> {
            shader.safeGetUniform("WORLDVIEW").set(view);shader.safeGetUniform("WORLDVIEWPROJ").set(new Matrix4f(proj).mul(view));
            shader.safeGetUniform("PROJ").set(proj);shader.safeGetUniform("EXTRA_ACTOR_UNIFORM1").set(frame.body());
            shader.safeGetUniform("EXTRA_ACTOR_UNIFORM2").set(frame.joints());shader.safeGetUniform("EXTRA_ACTOR_UNIFORM3").set(frame.flow());
            shader.safeGetUniform("EXTRA_ACTOR_UNIFORM4").set(frame.focus());
            shader.safeGetUniform("MobLightUv").set((float)LightTexture.block(light),(float)LightTexture.sky(light));
            shader.safeGetUniform("MobFog").set(fog.color());shader.safeGetUniform("MobFogRange").set(fog.start(),fog.end());
            var state=WorldDrawState.capture(true,0,1,2);
            int result=-1;
            try{
                RenderSystem.enableBlend();RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.disableCull();
                Minecraft.getInstance().gameRenderer.lightTexture().turnOnLightLayer();
                RenderSystem.setShaderTexture(0,cellsId);RenderSystem.setShaderTexture(1,rigId);
                var buf=geometry();buf.bind();
                boolean read=QA&&REQUESTS.remove(r.victim())&&GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)==0;
                int q=read?GL15.glGenQueries():0;
                try{if(read)GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,q);try{buf.drawWithShader(view,proj,shader);}
                    finally{if(read)GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);}
                    if(read)result=GL15.glGetQueryObjecti(q,GL15.GL_QUERY_RESULT);
                }finally{if(read)GL15.glDeleteQueries(q);}
            }finally{
                 state.close();
            }
            if(QA){
                var old=PROBES.get(r.victim());PROBES.put(r.victim(),new Probe(r.mode(),r.tile(),frame.speed(),frame.pose(),frame.impact(),
                        frame.collapse(),frame.gather(),old==null?1:old.draws+1,result<0&&old!=null&&old.mode==r.mode()?old.samples:result,replaced));
            }
        });
        return true;
    }
    private static VertexBuffer geometry(){
        if(mesh!=null)return mesh;
        return mesh=ParticleUvMesh.upload(0,864);
    }
}

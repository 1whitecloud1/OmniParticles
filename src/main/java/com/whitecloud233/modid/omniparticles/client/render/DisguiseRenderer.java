package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.combat.DisguiseWire;
import com.whitecloud233.modid.omniparticles.combat.GrainDecoy;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.Config;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;

/** One authored world body, one borrowed figure and a distinct owner eye projection.
 * No full duplicate player model. Public methods at the bottom are native QA counters only. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class DisguiseRenderer {
    private static final Map<UUID,DisguiseWire.Frame> FRAMES=new HashMap<>();
    private static ShaderInstance shader;
    private static final float[] STILL={0,0,0,-1}, NEUTRAL={128f/127.5f-1,128f/127.5f-1,0,0};
    private static final EquipmentSlot[] SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final ResourceLocation SILVER=new ResourceLocation("omniparticles","textures/blank.png");
    private DisguiseRenderer(){}
    public static boolean ready(){return shader!=null;}
    @Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class DisguisePrograms {
        @SubscribeEvent public static void registerDisguiseProgram(RegisterShadersEvent e){
            shader=null;
            try{var program=new ShaderInstance(e.getResourceProvider(),new ResourceLocation("omniparticles","disguise_body"),DefaultVertexFormat.POSITION_TEX);
                e.registerShader(program,v->{if(GL20.glGetProgrami(v.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE)shader=v;
                    LogUtils.getLogger().info("OMNI_DISGUISE_PROGRAM linked={}",ready());});}
            catch(java.io.IOException|RuntimeException ex){LogUtils.getLogger().error("OMNI_DISGUISE_PROGRAM failed",ex);}
        }
    }
    private static net.minecraft.client.multiplayer.ClientLevel snapshotLevel;
    private static void scope(net.minecraft.client.multiplayer.ClientLevel level){
        if(snapshotLevel!=level){FRAMES.clear();snapshotLevel=level;}
    }
    public static void accept(DisguiseWire.Frame m){var mc=Minecraft.getInstance();scope(mc.level);if(mc.level==null||!mc.level.dimension().location().equals(m.level()))return;
        if(m.view().skill()!=0)FRAMES.put(m.owner(),m);else{FRAMES.remove(m.owner());
            if(mc.level.getEntity(m.id()) instanceof AbstractClientPlayer p&&p.getUUID().equals(m.owner()))CamoBackdrop.forget(p);}
    }
    @SubscribeEvent public static void clearDisguiseWorld(ClientPlayerNetworkEvent.LoggingOut e){FRAMES.clear();snapshotLevel=null;}
    @SubscribeEvent public static void leaveDisguise(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel()==snapshotLevel&&e.getEntity() instanceof AbstractClientPlayer p){var f=FRAMES.get(p.getUUID());
            if(f!=null&&f.id()==p.getId())FRAMES.remove(p.getUUID());CamoBackdrop.forget(p);}
    }
    private static DisguiseWire.State state(AbstractClientPlayer p){
        scope(Minecraft.getInstance().level);
        if(p.level()!=snapshotLevel)return null;
        var f=FRAMES.get(p.getUUID());return f!=null&&f.id()==p.getId()&&f.level().equals(p.level().dimension().location())?f.view():null;
    }
    private static int form(AbstractClientPlayer p){return switch(ClientMorphs.current(p).form()){case "human"->0;case "cube"->1;case "swarm"->2;default->-1;};}
    public static boolean active(AbstractClientPlayer p){return ready()&&form(p)>=0&&state(p)!=null&&!p.isSleeping()&&!p.isPassenger()&&p.isAlive();}
    private static long shadowSkips,shadowKept,emptySwings;
    public static boolean hideShadow(AbstractClientPlayer p){
        var v=state(p);if(v==null||v.skill()!=7)return false;
        var look=CombatAppearance.look(p);boolean hidden=(v.flags()&1)!=0 && (v.flags()&2)==0 && look!=null&&look.camouflaged();
        if(testing&&p==Minecraft.getInstance().player){if(hidden)shadowSkips++;else shadowKept++;}
        return hidden;
    }
    public static long skippedShadows(){return shadowSkips;}
    public static long retainedShadows(){return shadowKept;}
    public static long emptySwings(){return emptySwings;}
    @SubscribeEvent public static void emptyAttack(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickEmpty e){
        var p=Minecraft.getInstance().player;if(e.getEntity()!=p||p==null)return;
        var v=state(p);if(v!=null&&v.skill()==7&&(v.flags()&1)!=0){
            if(testing)emptySwings++;
            com.whitecloud233.modid.omniparticles.client.OmniInput.send("disguise_whiff","",com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase.TAP);
        }
    }
    static boolean world(RenderPlayerEvent.Pre e,AbstractClientPlayer p,float size){
        if(!active(p))return false;
        var pose=form(p)==0 ? VanillaBodyPose.capture(e,p,true) : null;
        boolean drawn=owner(p,e.getPoseStack().last().pose(),RenderSystem.getProjectionMatrix(),e.getPartialTick(),size,e.getPackedLight(),false,false,pose);
        if(drawn && pose!=null) HumanGrains.drawHeldItems(e,size,p,pose);
        return drawn;
    }
    static boolean eyes(RenderLevelStageEvent e,AbstractClientPlayer p,boolean rim){
        if(!active(p))return false;
        int packed=Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(p,e.getPartialTick());
        return owner(p,new Matrix4f(),e.getProjectionMatrix(),e.getPartialTick(),Forms.effectiveScale(p,ClientMorphs.current(p)),packed,true,rim,null);
    }
    private static int unit(double x,int steps){return (int)Math.round(Mth.clamp(x,0,1)*steps);}
    private static int poseWord(boolean figure,int pose,boolean live,double now,long start,long deadline,long due){
        int split=live?unit((now-start)/6.,255):0;
        int swap=due>0?unit(1-(due-now)/8.,255):0;
        int ending=live?unit(1-(deadline-now)/40.,31):0;
        return figure?(pose+4*split+1024*swap+262144*ending):((live?1:0)+2*split+512*swap+131072*ending);
    }
    private static boolean owner(AbstractClientPlayer p,Matrix4f root,Matrix4f proj,float pt,float size,int packed,boolean eyes,boolean rim,VanillaBodyPose pose){
        var s=state(p);if(s==null||shader==null)return false;
        double now=p.level().getGameTime()+pt;float yaw=Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot);
        Vec3 pos=p.getPosition(pt);float[] data=new float[4];
        var gear=CombatAppearance.look(p);BitSet hide=gear==null?new BitSet():(BitSet)gear.hidden().clone();
        int word;
        if(s.skill()==5){
            boolean live=(s.flags()&1)!=0;var actor=live?p.level().getEntity(s.actor()):null;
            Vec3 goal=actor==null?s.at():actor.getPosition(pt),d=live?goal.subtract(pos):Vec3.ZERO;
            double rad=Math.toRadians(yaw),c=Math.cos(rad),v=Math.sin(rad);
            data[0]=(float)((d.x*c+d.z*v)*16/size);data[1]=(float)(d.y*16/size);data[2]=(float)((d.x*v-d.z*c)*16/size);
            if(!live && now<s.deadline()&&eyes){var cam=Minecraft.getInstance().gameRenderer.getMainCamera();
                data[3]=com.whitecloud233.modid.omniparticles.combat.DecoyCompass.screen(s.bearing(),cam.getYRot());}
            hide.andNot(s.loan());
            word=poseWord(false,0,live,now,s.start(),s.deadline(),s.swap());
        }else{
            boolean on=(s.flags()&1)!=0,wet=(s.flags()&2)!=0,armed=(s.flags()&4)!=0;
            int stability=on?unit(Math.min(wet?.65:1,(now-s.start())/12.),63):0;
            int phase=on?(stability==63?2:1):0;int age=s.pulse()>=0?Math.max(0,Math.min(255,(int)Math.floor((now-s.pulse())*1.5))):255;
            word=stability+(wet?64:0)+phase*128+age*512+(armed?131072:0);
            int[] sampler=CamoBackdrop.sample(p,size,pt);for(int i=0;i<4;i++)data[i]=sampler[i];
        }
        var motion=BodyCoatMotion.sample(p,yaw,pt,size);
        float[] gait={quant(motion.speed(),255),Math.round(motion.stride()*256/(float)(2*Math.PI))%256*(float)(2*Math.PI)/256,
            quant(motion.fall(),255),motion.impact()<0?-1:quant(motion.impact(),254)};
        boolean compressed=Forms.growthCompressed(p);int stage=ClientMorphs.current(p).scale()!=1?0:size>=3.19f?4:size>=2.49f?3:size>=1.79f?2:size>1.001f||compressed?1:0;
        float[] tail={Math.round((motion.lateral()+1)*127.5f)/127.5f-1,Math.round((motion.forward()+1)*127.5f)/127.5f-1,
            stage+(compressed&&stage>0?8:0),0x97b*4097f};
        int[] armor=new int[4];for(int i=0;i<4;i++)armor[i]=armor(p,SLOTS[i]);
        return draw(p.getId(),root,proj,yaw,packed,s.skill(),form(p),size,word,(float)(((p.tickCount+pt)/20.)%600),eyes,rim,
            ElementPalette.coatCode(p),data,gait,tail,armor,BodyMaterial.skin(p),hide,ArmSkin.of(p),pose);
    }
    private static float quant(float v,int max){return unit(v,max)/(float)max;}
    private static int armor(AbstractClientPlayer p,EquipmentSlot slot){if(!(p.getItemBySlot(slot).getItem() instanceof ArmorItem a))return 0;
        return ArmorAppearance.paletteIndex(a.getMaterial());}
    public static void figure(GrainDecoy actor,ResourceLocation skin,Matrix4f root,float pt,int packed){
        if(!ready())return;var meta=actor.figure();if(!meta.contains("since"))return;
        int[] armor=meta.getIntArray("armor");if(armor.length!=4)return;
        long since=meta.getLong("since");double now=actor.level().getGameTime()+pt;
        int word=poseWord(true,meta.getInt("pose"),true,now,since,since+600,actor.swapBy());
        BitSet hide=BitSet.valueOf(meta.getLongArray("loan"));hide.flip(0,1728);
        var p=actor.getOwnerUUID()==null?null:actor.level().getPlayerByUUID(actor.getOwnerUUID());
        float time=(float)((((p==null?actor.tickCount:p.tickCount)+pt)/20.)%600);
        draw(actor.getId(),root,RenderSystem.getProjectionMatrix(),meta.getFloat("yaw"),packed,0,0,1,word,
                time,false,false,0,new float[4],STILL,NEUTRAL,armor,skin,hide,ArmSkin.owner(actor.getOwnerUUID()),null);
    }
    private static boolean draw(int actor,Matrix4f root,Matrix4f proj,float yaw,int packed,int skill,int form,float size,int word,float clock,
            boolean eyes,boolean rim,int coat,float[] data,float[] gait,float[] tail,int[] armor,ResourceLocation skin,BitSet hide,ArmSkin arms,VanillaBodyPose pose){
        var model=pose==null ? BodyCoatGeometry.modelFromRaw(yaw) : pose.bodyMatrix();
        var view=new Matrix4f(root).mul(model);
        var projection=new Matrix4f(proj);
        var fog=BodyFxFrame.fog();
        Runnable draw=() -> {
            arms.bind(shader);
            VanillaBodyPose.bind(shader,pose);
            shader.safeGetUniform("WORLD").set(model);shader.safeGetUniform("WORLDVIEW").set(view);shader.safeGetUniform("WORLDVIEWPROJ").set(new Matrix4f(projection).mul(view));shader.safeGetUniform("PROJ").set(projection);
            shader.safeGetUniform("Disguise").set((float)form,size,(float)word,clock);
            shader.safeGetUniform("Detail").set((float)skill,(float)coat,eyes?1f:0f,rim?1f:0f);
            shader.safeGetUniform("SkillData").set(data);shader.safeGetUniform("MotionA").set(gait);shader.safeGetUniform("MotionB").set(tail);
            shader.safeGetUniform("Armor").set((float)armor[0],(float)armor[1],(float)armor[2],(float)armor[3]);
            float[] words=ShaderGrainMask.words(hide);
            for(int i=0;i<18;i++)shader.safeGetUniform("Claim"+i).set(words[4*i],words[4*i+1],words[4*i+2],words[4*i+3]);
            shader.safeGetUniform("BodyLightUv").set((float)LightTexture.block(packed),(float)LightTexture.sky(packed));
            shader.safeGetUniform("BodyLight").set(-1f,1f,fog.start(),fog.end());shader.safeGetUniform("BodyFog").set(fog.color());
            var mc=Minecraft.getInstance();
            var state=WorldDrawState.capture(true,0,2);
            int lane=skill==0?0:eyes?3:skill==5?1:2;
            int query=testing&&(skill==0||mc.player!=null&&actor==mc.player.getId())&&GL15.glGetQueryi(GL15.GL_SAMPLES_PASSED,GL15.GL_CURRENT_QUERY)==0?GL15.glGenQueries():0;
            try{RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();if(eyes)RenderSystem.disableDepthTest();else RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(!eyes);RenderSystem.disableCull();
                mc.gameRenderer.lightTexture().turnOnLightLayer();RenderSystem.setShaderTexture(0,mc.getTextureManager().getTexture(skin).getId());
                var mesh=BodyCoatGeometry.mesh();mesh.bind();
                if(query!=0)GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED,query);
                try{mesh.drawWithShader(view,projection,shader);}finally{if(query!=0)GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);}
                if(query!=0){int fragments=GL15.glGetQueryObjecti(query,GL15.GL_QUERY_RESULT);var snap=new Sample(++serial,actor,skill,word,coat,fragments,
                    hide.cardinality(),(int)data[0],(int)data[1],(int)data[2],(int)data[3],eyes,rim);samples[lane]=snap;
                    if(traces[lane].size()>=512)traces[lane].removeFirst();traces[lane].addLast(snap);}
            }finally{if(query!=0)GL15.glDeleteQueries(query);state.close();}
        };
        if(eyes)draw.run();else BodyFxFrame.world(draw);
        return true;
    }
    public record Sample(long serial,int actor,int skill,int word,int coat,int fragments,int hidden,int bl,int br,int tl,int tr,boolean eyes,boolean rim){}
    private static boolean testing;private static long serial;private static final Sample[] samples=new Sample[4];
    @SuppressWarnings("unchecked") private static final ArrayDeque<Sample>[] traces=new ArrayDeque[]{new ArrayDeque<>(),new ArrayDeque<>(),new ArrayDeque<>(),new ArrayDeque<>()};
    public static void testing(boolean on){if(Boolean.getBoolean("omniparticles.nativeQa")){testing=on;Arrays.fill(samples,null);for(var trace:traces)trace.clear();shadowSkips=shadowKept=emptySwings=serial=0;}}
    public static Sample sample(int lane){return samples[lane];}
    public static List<Sample> history(int lane){return List.copyOf(traces[lane]);}
}

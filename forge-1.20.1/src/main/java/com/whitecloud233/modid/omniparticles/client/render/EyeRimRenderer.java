package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.ParticleUvMesh;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import net.minecraft.core.BlockPos;
import com.whitecloud233.modid.omniparticles.visual.EyeCues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import net.minecraft.world.level.LightLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** Authored owner eye-grains, drawn before held items and the real GUI. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT)
public final class EyeRimRenderer {
    private static final EyeRimMotion MOTION=new EyeRimMotion();
    private static final ResourceLocation PROGRAM=new ResourceLocation(Omniparticles.MODID,"morph_eye");
    private static final int CELLS=1728;
    private static final Matrix4f IDENTITY=new Matrix4f();
    private static ShaderInstance shader;
    private static VertexBuffer mesh;
    private static net.minecraft.client.multiplayer.ClientLevel level;
    private static EyeCues.Cue cue;
    private static long cueBorn;
    private static long draws,cues;
    private static int probe=-1;
    private static Boolean qaRim;
    private static Sample sample=new Sample(0,0,0,0,0f,false,false);

    private EyeRimRenderer() {}

    public record Sample(long draws, int cameraWord, int autoCode, int vertices, float phase, boolean rim, boolean swell) {}

    public static boolean linked() {return shader!=null;}
    public static Sample sample() {return sample;}
    public static long receivedCount() {return cues;}
    private static boolean qa() {return Boolean.getBoolean("omniparticles.nativeQa");}
    public static void probe(int id) { if (qa()) probe=id; }
    public static void qaRim(Boolean value) { if (qa()) qaRim=value; }

    @Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent public static void register(RegisterShadersEvent event) {
            shader=null;
            try {
                var compiled=new ShaderInstance(event.getResourceProvider(),PROGRAM,DefaultVertexFormat.POSITION_TEX);
                event.registerShader(compiled,value -> {
                    if (GL20.glGetProgrami(value.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE) shader=value;
                    LogUtils.getLogger().info("OMNI_EYE_PROGRAM linked={}",shader!=null);
                });
            } catch (java.io.IOException | RuntimeException failure) {
                LogUtils.getLogger().error("OMNI_EYE_PROGRAM linked=false",failure);
            }
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        if(level!=mc.level) {
            level=mc.level;
            MOTION.reset();
            cue=null;
        }
        if (level==null||mc.player==null) return;
        MOTION.observe(mc.player,ClientMorphs.current(mc.player),level.getGameTime()/20.,
                mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity()==mc.player);
    }

    public static void accept(EyeCues.Cue msg) {
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if (player==null || mc.level==null || player.getId()!=msg.actor() || !player.getUUID().equals(msg.owner())
                || !mc.level.dimension().location().equals(msg.dimension()) || msg.kind()!=EyeCues.SOUL_FLOAT) return;
        cue=msg;
        cueBorn=mc.level.getGameTime();
        if (qa()) {
            cues++;
            LogUtils.getLogger().info("OMNI_EYE_CUE kind={} owner={} tick={}",msg.kind(),player.getId(),cueBorn);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if (shader==null||level==null||player==null||player.isInvisible()||player.isSpectator()||!player.isAlive()
                || !mc.options.getCameraType().isFirstPerson() || event.getCamera().getEntity()!=player
                || mc.options.hideGui || mc.screen!=null) return;
        var body=ClientMorphs.current(player);
        if(body.nativeBody() || body.form().equals("boat") || ClientPassage.active(player)) return;
        var now=(level.getGameTime()+event.getPartialTick())/20.;
        var frame=MOTION.sample(now);
        boolean show=qaRim==null ? Config.FIRST_PERSON_RIM.get():qaRim;
        if(DisguiseRenderer.eyes(event,player,show))return;
        double age=cue==null ? -1 : now-cueBorn/20.;
        if(cue!=null && (age>=20d/30 || cue.actor()!=player.getId() || !cue.owner().equals(player.getUUID()))) cue=null;
        int auto=cue!=null && age>=0 && age<.62 && !body.style().equals("squeeze") ? cue.kind():0;
        if ((!show||!frame.showsRim()) && auto==0) return;
        if (mesh==null) makeMesh();
        var at=BlockPos.containing(player.getEyePosition());
        float light=.34f+.66f*Math.max(level.getBrightness(LightLayer.SKY,at),level.getBrightness(LightLayer.BLOCK,at))/15f;
        boolean swell=body.scale()==1 && (Forms.actualGrowth(player)>1.0001||Forms.growthCompressed(player));

        shader.safeGetUniform("RimPose").set(frame.from(),frame.to(),frame.phase(),show?1f:0f);
        shader.safeGetUniform("RimMotion").set((float)(now%1024),frame.trailX(),frame.trailZ(),frame.lag());
        shader.safeGetUniform("RimAuto").set(auto,auto==0?0f:(float)(Math.floor(age*60)/60),
                auto==0?0f:(float)(20d/30-age),swell?1f:0f);
        shader.safeGetUniform("RimLight").set(light,ElementPalette.elementCode(player),0f,0f);
        shader.safeGetUniform("RimArmor").set(armor(player,EquipmentSlot.HEAD),armor(player,EquipmentSlot.CHEST),
                armor(player,EquipmentSlot.LEGS),armor(player,EquipmentSlot.FEET));
        shader.safeGetUniform("PROJ").set(event.getProjectionMatrix());

        int test=probe;
        probe=-1;
        int width=mc.getMainRenderTarget().viewWidth,height=mc.getMainRenderTarget().viewHeight;
        // Keep the eye layer out of world depth, including QA frame capture.
        try (var state = WorldDrawState.capture(false, 0);
             EyeRimProbe pixels = test >= 0 ? EyeRimProbe.capture(width, height) : null) {
            RenderSystem.enableBlend();
            RenderSystem.depthMask(false);
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            ArmSkin.of(player).bind(shader);
            RenderSystem.setShaderTexture(0,mc.getTextureManager().getTexture(BodyMaterial.skin(player)).getId());
            mesh.bind();
            mesh.drawWithShader(IDENTITY,event.getProjectionMatrix(),shader);
            if(qa()) {
                sample=new Sample(++draws,frame.lag(),auto,CELLS*24,frame.phase(),show,swell);
                if(pixels!=null) pixels.compare(test,sample);
            }
        }
    }

    private static float armor(net.minecraft.world.entity.player.Player p, EquipmentSlot slot) {
        if (!(p.getItemBySlot(slot).getItem() instanceof ArmorItem i)) return 0;
        return ArmorAppearance.paletteIndex(i.getMaterial());
    }

    private static void makeMesh() {
        mesh=ParticleUvMesh.upload(0,CELLS);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        cue=null;
        level=null;
        qaRim=null;
        probe=-1;
        draws=cues=0;
        sample=new Sample(0,0,0,0,0,false,false);
        MOTION.reset();
    }
}
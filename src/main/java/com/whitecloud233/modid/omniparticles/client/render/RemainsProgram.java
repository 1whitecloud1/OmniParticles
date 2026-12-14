package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.body.RemainsCue;
import com.whitecloud233.modid.omniparticles.body.RemainsPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** One draw of the authored death actor. No temporary player, blocks, items or Java particles. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class RemainsProgram {
    private static ShaderInstance shader;
    private RemainsProgram() {}
    public static boolean ready() {return shader!=null;}

    @SubscribeEvent public static void register(RegisterShadersEvent e) {
        shader=null;
        try {
            var program=new ShaderInstance(e.getResourceProvider(),new ResourceLocation(Omniparticles.MODID,"morph_remains"),
                    DefaultVertexFormat.POSITION_TEX);
            e.registerShader(program,v->{
                if(GL20.glGetProgrami(v.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE) shader=v;
                LogUtils.getLogger().info("OMNI_REMAINS_PROGRAM linked={} grains={}",shader!=null,BodyCoatGeometry.CELLS);
            });
        } catch(java.io.IOException|RuntimeException failure) {
            // Never hide the actual player or their death animation behind a broken program.
            LogUtils.getLogger().error("OMNI_REMAINS_PROGRAM linked=false",failure);
        }
    }

    /** Inverse of BodyCoatGeometry.modelFromRaw: source Y is up, forward is -Z, one block is 16 units. */
    static Vec3 modelVector(Vec3 v,float yaw) {
        double r=Math.toRadians(yaw),c=Math.cos(r),s=Math.sin(r);
        return new Vec3((v.x*c+v.z*s)*16,v.y*16,(v.x*s-v.z*c)*16);
    }

    static boolean draw(Matrix4f cameraView,Vec3 camera,RemainsCue cue,ResourceLocation skin,int light,
                        Vec3 anchor,Vec3 goal,Vec3 ground,float phase,float standScale) {
        if(shader==null)return false;
        var model=BodyCoatGeometry.modelFromRaw(cue.yaw());
        var view=new Matrix4f(cameraView).translate((float)(anchor.x-camera.x),(float)(anchor.y-camera.y),
                        (float)(anchor.z-camera.z)).mul(model);
        var projection=new Matrix4f(RenderSystem.getProjectionMatrix());
        var drift=modelVector(cue.drift(),cue.yaw());
        var stand=modelVector(goal.subtract(anchor),cue.yaw());
        var pile=modelVector(ground.subtract(anchor),cue.yaw());
        var colors=cue.palette();
        var fog=BodyFxFrame.fog();
        BodyFxFrame.world(() -> {
            ArmSkin.owner(cue.owner()).bind(shader);
            shader.safeGetUniform("EXTRA_ACTOR_UNIFORM1").set(phase,cue.scale(),(float)RemainsPalette.word(colors),2f);
            shader.safeGetUniform("EXTRA_ACTOR_UNIFORM2").set((float)drift.x,(float)drift.y,(float)drift.z,standScale);
            shader.safeGetUniform("EXTRA_ACTOR_UNIFORM3").set((float)stand.x,(float)stand.y,(float)stand.z,0f);
            shader.safeGetUniform("EXTRA_ACTOR_UNIFORM4").set((float)pile.x,(float)pile.y,(float)pile.z,0f);
            shader.safeGetUniform("RemainsDyes").set((float)RemainsPalette.dye(colors.head()),(float)RemainsPalette.dye(colors.chest()),
                    (float)RemainsPalette.dye(colors.legs()),(float)RemainsPalette.dye(colors.feet()));
            shader.safeGetUniform("RemainsLightUv").set((float)LightTexture.block(light),(float)LightTexture.sky(light));
            shader.safeGetUniform("RemainsLight").set(-1f,0f,fog.start(),fog.end());
            shader.safeGetUniform("BodyFog").set(fog.color());
            shader.safeGetUniform("WORLDVIEW").set(view);
            shader.safeGetUniform("WORLDVIEWPROJ").set(new Matrix4f(projection).mul(view));

            var mc=Minecraft.getInstance();
            var state=WorldDrawState.capture(true,0,2);
            try {
                RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);
                RenderSystem.disableCull();
                mc.gameRenderer.lightTexture().turnOnLightLayer();
                RenderSystem.setShaderTexture(0,mc.getTextureManager().getTexture(skin).getId());
                var mesh=BodyCoatGeometry.mesh();mesh.bind();mesh.drawWithShader(view,projection,shader);
            } finally {
                 state.close();
            }
        });
        return true;
    }
}

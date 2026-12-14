package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** Actual 1,728 authored UV-grain mesh, trait-6 scoutBody() (not the separated mode-6 eye). */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ScoutBodyDraw {
    private static ShaderInstance shader;
    private ScoutBodyDraw(){}
    public static boolean ready(){return shader!=null;}
    @SubscribeEvent public static void shader(RegisterShadersEvent e){
        shader=null;
        try{var sh=new ShaderInstance(e.getResourceProvider(),new ResourceLocation("omniparticles","scout_body"),DefaultVertexFormat.POSITION_TEX);
            e.registerShader(sh,o->{if(GL20.glGetProgrami(o.getId(),GL20.GL_LINK_STATUS)==GL11.GL_TRUE)shader=o;
                LogUtils.getLogger().info("OMNI_SCOUT_BODY_PROGRAM linked={}",ready());});}
        catch(java.io.IOException|RuntimeException ex){LogUtils.getLogger().error("OMNI_SCOUT_BODY_PROGRAM failed",ex);}
    }
    private static float armor(AbstractClientPlayer p,EquipmentSlot slot){
        if(!(p.getItemBySlot(slot).getItem() instanceof ArmorItem i))return 0;
        return ArmorAppearance.paletteIndex(i.getMaterial());
    }
    static boolean draw(AbstractClientPlayer p,Matrix4f source,Matrix4f proj,float yaw,int packed,float sz,int phase,float q,Vec3 goal,double time,boolean pilot){
        if(shader==null)return false;int form=switch(ClientMorphs.current(p).form()){case "human"->0;case "cube"->1;case "swarm"->2;default->-1;};
        if(form<0)return false;var model=BodyCoatGeometry.modelFromRaw(yaw);Matrix4f view=new Matrix4f(source).mul(model);
        var projection=new Matrix4f(proj);
        var fog=BodyFxFrame.fog();
        BodyFxFrame.world(() -> {
            ArmSkin.of(p).bind(shader);
            shader.safeGetUniform("WORLD").set(model);shader.safeGetUniform("WORLDVIEW").set(view);shader.safeGetUniform("WORLDVIEWPROJ").set(new Matrix4f(projection).mul(view));shader.safeGetUniform("PROJ").set(projection);
            shader.safeGetUniform("ScoutState").set((float)form,sz,(float)(1+phase*2+Math.round(q*255)*16),(float)(time%600));
            shader.safeGetUniform("ScoutGoal").set((float)goal.x,(float)goal.y,(float)goal.z,(float)ElementPalette.coatCode(p));
            shader.safeGetUniform("ScoutView").set(pilot?(com.whitecloud233.modid.omniparticles.Config.FIRST_PERSON_RIM.get()?2f:1f):0f);
            shader.safeGetUniform("ScoutArmor").set(armor(p,EquipmentSlot.HEAD),armor(p,EquipmentSlot.CHEST),armor(p,EquipmentSlot.LEGS),armor(p,EquipmentSlot.FEET));
            shader.safeGetUniform("BodyLightUv").set((float)LightTexture.block(packed),(float)LightTexture.sky(packed));
            shader.safeGetUniform("BodyLight").set(-1f,1f,fog.start(),fog.end());
            shader.safeGetUniform("BodyFog").set(fog.color());
            var mc=Minecraft.getInstance();
            var state=WorldDrawState.capture(true,0,2);
            try{RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.disableCull();
                mc.gameRenderer.lightTexture().turnOnLightLayer();RenderSystem.setShaderTexture(0,mc.getTextureManager().getTexture(BodyMaterial.skin(p)).getId());
                var mesh=BodyCoatGeometry.mesh();mesh.bind();mesh.drawWithShader(view,projection,shader);
            }finally{state.close();}
        });
        return true;
    }
}


package com.whitecloud233.modid.omniparticles.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The native target is hittable; only the borrowed, posed odd grains are drawn. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GrainDecoyRenderer extends EntityRenderer<GrainDecoy>{
    private GrainDecoyRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(GrainDecoy.type(),GrainDecoyRenderer::new);}
    @Override public void render(GrainDecoy actor,float yaw,float pt,PoseStack stack,MultiBufferSource sink,int packed){
        DisguiseRenderer.figure(actor,getTextureLocation(actor),stack.last().pose(),pt,packed);
    }
    @Override public ResourceLocation getTextureLocation(GrainDecoy actor){
        var owner=actor.getOwnerUUID();var mc=Minecraft.getInstance();var conn=mc.getConnection();var info=conn==null||owner==null?null:conn.getPlayerInfo(owner);
        return info!=null?info.getSkinLocation():owner!=null?DefaultPlayerSkin.getDefaultSkin(owner):DefaultPlayerSkin.getDefaultSkin(new java.util.UUID(0,0));
    }
}

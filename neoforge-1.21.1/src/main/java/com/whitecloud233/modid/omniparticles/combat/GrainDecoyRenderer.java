package com.whitecloud233.modid.omniparticles.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** The native target is hittable; only the borrowed, posed odd grains are drawn. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class GrainDecoyRenderer extends EntityRenderer<GrainDecoy>{
    private GrainDecoyRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(GrainDecoy.type(),GrainDecoyRenderer::new);}
    @Override public void render(GrainDecoy actor,float yaw,float pt,PoseStack stack,MultiBufferSource sink,int packed){
        DisguiseRenderer.figure(actor,getTextureLocation(actor),stack.last().pose(),pt,packed);
    }
    @Override public ResourceLocation getTextureLocation(GrainDecoy actor){
        var owner=actor.getOwnerUUID();var mc=Minecraft.getInstance();var conn=mc.getConnection();var info=conn==null||owner==null?null:conn.getPlayerInfo(owner);
        return info!=null?info.getSkin().texture():owner!=null?DefaultPlayerSkin.get(owner).texture():DefaultPlayerSkin.get(new java.util.UUID(0,0)).texture();
    }
}

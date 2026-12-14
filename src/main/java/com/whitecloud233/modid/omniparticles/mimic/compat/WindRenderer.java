package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original grain geometry in the three authored wind palettes. Works for the live entity and the preview proxy. */
@Mod.EventBusSubscriber(modid=Omniparticles.MODID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class WindRenderer<T extends Entity> extends EntityRenderer<T> {
    private static final ResourceLocation WHITE = new ResourceLocation(Omniparticles.MODID,"textures/grains/white.png");
    private final ModelPart grain;

    private WindRenderer(EntityRendererProvider.Context context) {
        super(context);
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("grain",CubeListBuilder.create().texOffs(0,0)
            .addBox(-8,-8,-8,16,16,16), PartPose.ZERO);
        grain=LayerDefinition.create(mesh,64,32).bakeRoot().getChild("grain");
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WindForms.BREEZE,WindRenderer::new);
        event.registerEntityRenderer(WindForms.GALE,WindRenderer::new);
        event.registerEntityRenderer(WindForms.WIND,WindRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(T entity) { return WHITE; }

    @Override public void render(T e,float yaw,float partial,PoseStack pose,MultiBufferSource out,int light) {
        if (e.isInvisible()) return;
        float age=e.tickCount+partial;
        var v=out.getBuffer(RenderType.entityTranslucent(WHITE));
        boolean mob=e.getType()==WindForms.BREEZE;
        boolean gale=e.getType()==WindForms.GALE;
        int dark=mob?0x486a8c:gale?0x66889f:0x9aafb4;
        int medium=mob?0x80b8bb:gale?0x99cece:0xc8dedb;
        int bright=mob?0xd7ece4:gale?0xdce9e4:0xf1f3e9;
        pose.pushPose();
        try {
            if (mob) {
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                float bob=Mth.sin(age*.17F)*.042F;
                cube(pose,v,0,1.45F+bob,0,.50F,.46F,.49F,dark,1,light);
                cube(pose,v,0,1.65F+bob,0,.55F,.1F,.54F,medium,1,light);
                for (int side=-1; side<=1; side+=2) {
                    cube(pose,v,.125F*side,1.48F+bob,.252F,.12F,.053F,.035F,bright,1,0xf000f0);
                    cube(pose,v,.31F*side,1.12F-bob,0,.095F,.34F,.095F,medium,1,light);
                }
            } else {
                pose.translate(0,e.getBbHeight()*.5F,0);
                pose.mulPose(Axis.ZP.rotation(age*.15F));
                float width=e.getBbWidth();
                pose.scale(width,width,width);
                cube(pose,v,0,0,0,.43F,.43F,.43F,bright,1,0xf000f0);
            }
            int count=mob?28:16;
            for (int i=0;i<count;i++) {
                float t=i/(float)count, angle=age*(gale?-.33F:.25F)+t*17.7F;
                float radius=mob?.065F+.247F*t:.41F-t*.1F;
                float y=mob?.065F+t*1.18F:-.30F+t*.60F;
                float size=mob?.075F+t*.065F:.185F;
                cube(pose,v,radius*Mth.cos(angle),y,radius*Mth.sin(angle),size,size*.75F,size,
                    i%4==0?bright:i%3==0?dark:medium,.81F,light);
            }
        } finally { pose.popPose(); }
        super.render(e,yaw,partial,pose,out,light);
    }

    private void cube(PoseStack pose,VertexConsumer out,float x,float y,float z,float sx,float sy,float sz,
                      int color,float alpha,int light) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.scale(sx,sy,sz);
        grain.render(pose,out,light,OverlayTexture.NO_OVERLAY,
            ((color>>16)&255)/255F,((color>>8)&255)/255F,(color&255)/255F,alpha);
        pose.popPose();
    }
}

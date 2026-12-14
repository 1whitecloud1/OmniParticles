package com.whitecloud233.modid.omniparticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import com.whitecloud233.modid.omniparticles.client.render.external.ExternalMobParticles;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Only the base EntityModel submission after that entity's prepareMobModel/setupAnim.
 * Do not cancel the Forge Pre event: original animation, armor, overlays, names, shadows
 * and mod-specific render layers remain owned by the native renderer. */
@Mixin(LivingEntityRenderer.class)
abstract class ExternalMobBodyMixin {
    @Unique private static final String OMNI_RENDER="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    @Unique private RenderType omni$material;
    @ModifyArg(method=OMNI_RENDER,at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),index=0,require=0)
    private RenderType omni$rememberMaterial(RenderType type){omni$material=type;return type;}
    @SuppressWarnings({"rawtypes","unchecked"})
    @Redirect(method=OMNI_RENDER,at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"),require=0)
    private void omni$drawExternalBody(EntityModel model,PoseStack modelPose,VertexConsumer nativeBody,int light,int overlay,
                                        float red,float green,float blue,float alpha,LivingEntity mob,float yaw,float partial,
                                        PoseStack entry,MultiBufferSource buffers,int incomingLight){
        if(MobParticleRenderer.externalRow(mob)!=null){
            var renderer=(LivingEntityRenderer)(Object)this;
            if(ExternalMobParticles.drawBase(mob,model,renderer.getTextureLocation(mob),omni$material,modelPose,nativeBody,
                                             light,overlay,red,green,blue,alpha,partial))return;
        }
        model.renderToBuffer(modelPose,nativeBody,light,overlay,red,green,blue,alpha);
    }
}

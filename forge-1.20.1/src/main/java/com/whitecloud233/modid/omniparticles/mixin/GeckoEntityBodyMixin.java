package com.whitecloud233.modid.omniparticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.omniparticles.client.render.external.GeckoBodyAdapter;
import java.util.ArrayDeque;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional GeckoLib 4 bridge. No production imports from the optional library. */
@Pseudo
@Mixin(targets="software.bernie.geckolib.renderer.GeoEntityRenderer",remap=false)
abstract class GeckoEntityBodyMixin {
    @Unique private static final String BASE="actuallyRender(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/Entity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIIFFFF)V";
    @Unique private GeckoBodyAdapter.Frame omni$geoFrame;
    @Unique private static final String OMNI_RENDER_ARGS="(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    // Tuples hold the entity, stack and unscaled actor matrix. Nested renders get their own scope
    // even if they are not marked, so no nested pass can borrow the outer transform.
    @Unique private final ArrayDeque<Object[]> omni$geoOrigins=new ArrayDeque<>();

    @Inject(method={"render"+OMNI_RENDER_ARGS,"m_7392_"+OMNI_RENDER_ARGS},at=@At("HEAD"),require=0)
    private void omni$startEntity(Entity entity,float yaw,float partial,PoseStack pose,
            MultiBufferSource buffers,int light,CallbackInfo ci) {
        Matrix4f origin=entity instanceof LivingEntity live?GeckoBodyAdapter.origin(live,pose):null;
        if(origin!=null||!omni$geoOrigins.isEmpty())omni$geoOrigins.push(new Object[]{entity,pose,origin});
    }

    @Inject(method={"render"+OMNI_RENDER_ARGS,"m_7392_"+OMNI_RENDER_ARGS},at=@At("RETURN"),require=0)
    private void omni$endEntity(Entity entity,float yaw,float partial,PoseStack pose,
            MultiBufferSource buffers,int light,CallbackInfo ci) {
        var top=omni$geoOrigins.peek();
        if(top!=null&&top[0]==entity&&top[1]==pose)omni$geoOrigins.pop();
    }

    @SuppressWarnings("unchecked")
    @ModifyVariable(method=BASE,at=@At("HEAD"),argsOnly=true,index=6,require=0)
    private VertexConsumer omni$borrowBody(VertexConsumer original,PoseStack pose,Entity entity,@Coerce Object model,
            RenderType material,MultiBufferSource buffers,VertexConsumer out,boolean rerender,float pt,
            int light,int overlay,float red,float green,float blue,float alpha) {
        if(rerender||original==null||omni$geoFrame!=null||!(entity instanceof LivingEntity live))return original;
        var top=omni$geoOrigins.peek();
        if(top==null||top[0]!=entity||top[1]!=pose)return original;
        var origin=(Matrix4f)top[2];
        if(origin==null)return original;
        var renderer=(EntityRenderer<Entity>)(Object)this;
        omni$geoFrame=GeckoBodyAdapter.intercept(live,getClass().getName(),renderer.getTextureLocation(live),
                material,pose,origin,original,light,overlay,pt,alpha);
        return omni$geoFrame==null?original:omni$geoFrame.consumer();
    }

    @Inject(method=BASE,at=@At("RETURN"),require=0)
    private void omni$finishBody(PoseStack pose,Entity entity,@Coerce Object model,RenderType material,
            MultiBufferSource buffers,VertexConsumer out,boolean rerender,float pt,int light,int overlay,
            float red,float green,float blue,float alpha,CallbackInfo ci) {
        if(rerender)return;
        var frame=omni$geoFrame;
        if(frame!=null&&out==frame.consumer()){
            omni$geoFrame=null;
            frame.finish(pose);
        }
    }
}

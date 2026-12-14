package com.whitecloud233.modid.omniparticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.omniparticles.client.render.MobParticleRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unlike other supported mobs, dragon draws from EntityRenderer, not RenderLivingEvent.Pre. */
@Mixin(EnderDragonRenderer.class)
abstract class DragonParticleBodyMixin {
    @Inject(method="render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true)
    private void omniDrawDragonVictim(EnderDragon dragon,float yaw,float pt,PoseStack stack,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(MobParticleRenderer.drawLiving(dragon,stack,pt,light))ci.cancel();
    }
}

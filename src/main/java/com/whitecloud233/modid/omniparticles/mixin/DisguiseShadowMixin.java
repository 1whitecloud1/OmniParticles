package com.whitecloud233.modid.omniparticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.omniparticles.client.render.DisguiseRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only skips the vanilla ground shadow of an actually, perfectly camouflaged player. */
@Mixin(EntityRenderDispatcher.class)
public abstract class DisguiseShadowMixin {
    @Inject(method="renderShadow",at=@At("HEAD"),cancellable=true)
    private static void omni$disguiseShadow(PoseStack stack,MultiBufferSource sink,Entity actor,float strength,
            float partial,LevelReader level,float radius,CallbackInfo ci){
        if(actor instanceof AbstractClientPlayer p&&DisguiseRenderer.hideShadow(p))ci.cancel();
    }
}

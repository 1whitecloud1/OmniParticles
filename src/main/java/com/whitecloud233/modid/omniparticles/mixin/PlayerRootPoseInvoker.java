package com.whitecloud233.modid.omniparticles.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reuse the renderer's swimming, fall-flying and sleep orientation without drawing a second player. */
@Mixin(PlayerRenderer.class)
public interface PlayerRootPoseInvoker {
    @Invoker("setupRotations")
    void omni$setupPlayerRotations(AbstractClientPlayer player, PoseStack pose, float age, float yaw, float partialTick, float scale);
}

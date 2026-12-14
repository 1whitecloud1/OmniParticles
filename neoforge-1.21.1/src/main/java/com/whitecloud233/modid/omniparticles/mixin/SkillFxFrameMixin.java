package com.whitecloud233.modid.omniparticles.mixin;

import com.whitecloud233.modid.omniparticles.render.bedrock.SkillFxFrame;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class SkillFxFrameMixin {
    private static final String LEVEL_DRAW=
            "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V";

    @Inject(method="renderLevel",at=@At(value="INVOKE",target=LEVEL_DRAW))
    private void omni$beginSkillFrame(CallbackInfo ci) { SkillFxFrame.begin(); }

    // Iris LevelRenderer RETURN injectors complete its hand passes and final
    // composite. Only its caller can submit after all of them, before the hand depth clear.
    @Inject(method="renderLevel",at=@At(value="INVOKE",target=LEVEL_DRAW,shift=At.Shift.AFTER))
    private void omni$finishSkillFrame(CallbackInfo ci) { SkillFxFrame.finish(); }

    @Inject(method="renderLevel",at=@At("RETURN"))
    private void omni$discardSkillFrame(CallbackInfo ci) { SkillFxFrame.discard(); }
}

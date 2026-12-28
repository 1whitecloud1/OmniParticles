package com.whitecloud233.modid.omniparticles.mixin;

import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningReplay;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only offset the fully initialized local eye during a short opening handoff. */
@Mixin(Camera.class)
abstract class AwakeningCameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("RETURN"))
    private void omniparticles$awakeningEye(BlockGetter level, Entity actor, boolean detached, boolean inverse,
                                            float partial, CallbackInfo ci) {
        if (detached) return;
        Vec3 at = AwakeningReplay.cameraPosition((Camera) (Object) this, actor, partial);
        if (at != null) setPosition(at.x, at.y, at.z);
    }
}

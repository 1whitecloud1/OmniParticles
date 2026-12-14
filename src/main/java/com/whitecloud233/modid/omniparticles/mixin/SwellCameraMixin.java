package com.whitecloud233.modid.omniparticles.mixin;
import com.whitecloud233.modid.omniparticles.settings.client.SwellCamera;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.whitecloud233.modid.omniparticles.client.render.ClientPassage;

/** Change the requested third-person distance BEFORE vanilla's eight obstruction rays. */
@Mixin(Camera.class)
public abstract class SwellCameraMixin {
    @Shadow public abstract Vec3 getPosition();
    @Shadow protected abstract void setPosition(double x,double y,double z);
    /** Original eye position has been set; vanilla's orbit still clips the shifted origin. */
    @Inject(method="setup",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;setPosition(DDD)V",ordinal=0,shift=At.Shift.AFTER))
    private void omniparticles$passageAnchor(BlockGetter level,Entity actor,boolean detached,boolean inverse,
                                            float partial,CallbackInfo ci) {
        Vec3 delta=ClientPassage.cameraShift(actor,partial);
        if(delta.lengthSqr()>0){Vec3 at=getPosition();setPosition(at.x+delta.x,at.y+delta.y,at.z+delta.z);}
    }
    @ModifyArg(method="setup",at=@At(value="INVOKE",target="Lnet/minecraft/client/Camera;getMaxZoom(F)F"),index=0)
    private float omniparticles$requestedOrbit(float vanilla){return vanilla+(float)SwellCamera.extra();}
}
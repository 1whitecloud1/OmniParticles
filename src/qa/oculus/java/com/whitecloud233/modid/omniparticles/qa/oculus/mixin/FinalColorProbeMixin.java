package com.whitecloud233.modid.omniparticles.qa.oculus.mixin;

import com.mojang.blaze3d.vertex.VertexBuffer;
import com.whitecloud233.modid.omniparticles.qa.OculusSkillDepthSteps;
import com.whitecloud233.modid.omniparticles.qa.oculus.FinalColorAudit;
import com.whitecloud233.modid.omniparticles.qa.oculus.UserPackProbe;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Named userdev only: never part of the production jar or normal runClient. */
@Mixin(value=VertexBuffer.class,remap=false)
abstract class FinalColorProbeMixin {
    @Inject(method="_drawWithShader",at=@At("HEAD"),cancellable=true,remap=false)
    private void omniAuditCounterfactual(Matrix4f view, Matrix4f projection, ShaderInstance shader, CallbackInfo ci) {
        if (FinalColorAudit.suppressCounterfactual(shader)) ci.cancel();
    }
    // After the pack had the opportunity to override the write state in ShaderInstance.apply.
    @Inject(method="_drawWithShader",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/VertexBuffer;draw()V",remap=false),remap=false)
    private void omniAuditCurrentFramebuffer(Matrix4f view, Matrix4f projection, ShaderInstance shader, CallbackInfo ci) {
        FinalColorAudit.atRealDraw(shader);
        UserPackProbe.begin(shader.getName());
        int bodyFrame=FinalColorAudit.visibleFrame();
        if(bodyFrame>=0&&shader.getName().equals("omniparticles:morph_body"))
            OculusSkillDepthSteps.beforeBody(shader.getName(),bodyFrame);
        if (shader.getName().equals("omniparticles:bedrock_fx_20")) {
            int frame=FinalColorAudit.visibleFrame();
            if(frame>=0)OculusSkillDepthSteps.beforeDraw(shader.getName(),frame);
        }
    }

    @Inject(method="_drawWithShader",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/VertexBuffer;draw()V",shift=At.Shift.AFTER,remap=false),remap=false)
    private void omniAuditAfterDraw(Matrix4f view, Matrix4f projection, ShaderInstance shader, CallbackInfo ci) {
        UserPackProbe.end(shader.getName());
        if(shader.getName().equals("omniparticles:bedrock_fx_20") && FinalColorAudit.visibleFrame()>=0)
            OculusSkillDepthSteps.afterDraw();
        if(shader.getName().equals("omniparticles:morph_body") && FinalColorAudit.visibleFrame()>=0)
            OculusSkillDepthSteps.afterBody();
    }
}

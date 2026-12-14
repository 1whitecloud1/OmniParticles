package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.mixin.PlayerRootPoseInvoker;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A render-local snapshot. Forge posts Player.Pre AFTER selecting the player's
 * hand poses but BEFORE LivingEntityRenderer runs prepareMobModel/setupAnim.
 * The replacement draws the held items now and may draw the body after Oculus
 * composition. Never retain a reference to the shared mutable PlayerModel.
 */
final class VanillaBodyPose {
    private final float yaw;
    private final Matrix4f actor;
    private Matrix4f head, torso, leftArm, rightArm, leftLeg, rightLeg;

    private VanillaBodyPose(float yaw, Matrix4f actor) {
        this.yaw = yaw;
        this.actor = actor;
    }

    static VanillaBodyPose capture(RenderPlayerEvent.Pre event, AbstractClientPlayer player, boolean skinning) {
        var renderer = event.getRenderer();
        var model = renderer.getModel();
        float pt = event.getPartialTick(), age = player.tickCount + pt;
        float yaw = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
        var vehicle = player.getVehicle();
        boolean seated = vehicle != null && vehicle.shouldRiderSit();
        if (seated && vehicle instanceof LivingEntity mount) {
            float base = Mth.rotLerp(pt, mount.yBodyRotO, mount.yBodyRot);
            float twist = Mth.clamp(Mth.wrapDegrees(headYaw - base), -85f, 85f);
            yaw = headYaw - twist + (twist * twist > 2500f ? .2f * twist : 0f);
        }
        float walk = seated ? 0f : player.walkAnimation.position(pt);
        float speed = seated ? 0f : Math.min(1f, player.walkAnimation.speed(pt));
        model.attackTime = player.getAttackAnim(pt);
        model.riding = seated;
        model.young = player.isBaby();
        model.prepareMobModel(player, walk, speed, pt);
        model.setupAnim(player, walk, speed, age, Mth.wrapDegrees(headYaw - yaw), player.getViewXRot(pt));

        boolean swim = player.getSwimAmount(pt) > 0;
        Matrix4f root = null;
        if (swim || player.isFallFlying() || player.isAutoSpinAttack() || player.isSleeping()) {
            var stack = new PoseStack();
            if (player.isSleeping() && player.getBedOrientation() != null) {
                var dir = player.getBedOrientation();
                float shift = player.getEyeHeight(net.minecraft.world.entity.Pose.STANDING) - .1f;
                stack.translate(-dir.getStepX() * shift, 0, -dir.getStepZ() * shift);
            }
            ((PlayerRootPoseInvoker)(Object)renderer).omni$setupPlayerRotations(player, stack, age, yaw, pt, player.getScale());
            root = new Matrix4f(stack.last().pose());
        }
        var frame = new VanillaBodyPose(yaw, root);
        if (!skinning) return frame;

        // Empty upright walkers retain the authored stride, grain drift and breathing.
        // While using either hand, vanilla owns BOTH arms (bow, crossbow, shield,
        // attacks, tool actions, Forge arm poses) and the corresponding torso twist.
        boolean whole = model.crouching || swim || seated || player.isAutoSpinAttack();
        boolean upper = whole || model.attackTime > 0f || player.swinging || player.isUsingItem()
                || model.leftArmPose != HumanoidModel.ArmPose.EMPTY
                || model.rightArmPose != HumanoidModel.ArmPose.EMPTY;
        var local = new PoseStack();
        if (whole || model.head.xRot != 0f || model.head.yRot != 0f || model.head.zRot != 0f)
            frame.head = joint(local, model.head, 0, 24);
        if (upper) {
            frame.torso = joint(local, model.body, 0, 24);
            frame.leftArm = joint(local, model.leftArm, 5, 22);
            frame.rightArm = joint(local, model.rightArm, -5, 22);
        }
        if (whole) {
            frame.leftLeg = joint(local, model.leftLeg, 2, 12);
            frame.rightLeg = joint(local, model.rightLeg, -2, 12);
        }
        return frame;
    }

    /** Source grain coordinates are pixels from the feet, Java model-part coordinates
     * are local blocks with positive Y down. Use the actual joint, not the hand anchor
     * (PlayerModel adds a separate half-pixel grip correction for narrow arms). */
    private static Matrix4f joint(PoseStack local, ModelPart part, float x, float y) {
        local.pushPose();
        part.translateAndRotate(local);
        var result = new Matrix4f().translation(0, 24, 0).scale(16, -16, 16)
                .mul(local.last().pose()).scale(1f / 16, -1f / 16, 1f / 16).translate(-x, -y, 0);
        local.popPose();
        return result;
    }

    Matrix4f bodyMatrix() {
        return actor == null ? BodyCoatGeometry.modelFromRaw(yaw)
                : new Matrix4f(actor).scale(1f / 16, -1f / 16, 1f / 16).translate(0, -24, 0);
    }

    void rotate(PoseStack stack) {
        if (actor == null) stack.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        else {
            stack.last().pose().mul(actor);
            stack.last().normal().mul(new Matrix3f(actor));
        }
    }

    /** Reset the switches on every draw, including previews, nonhumans and transits. */
    static void bind(ShaderInstance shader, VanillaBodyPose pose) {
        boolean head = pose != null && pose.head != null;
        boolean arms = pose != null && pose.torso != null;
        boolean legs = pose != null && pose.leftLeg != null;
        shader.safeGetUniform("BodyJoints").set(head ? 1f : 0f, arms ? 1f : 0f, legs ? 1f : 0f);
        if (head) shader.safeGetUniform("BodyHeadPose").set(pose.head);
        if (arms) {
            shader.safeGetUniform("BodyTorsoPose").set(pose.torso);
            shader.safeGetUniform("BodyArmPoseL").set(pose.leftArm);
            shader.safeGetUniform("BodyArmPoseR").set(pose.rightArm);
        }
        if (legs) {
            shader.safeGetUniform("BodyLegPoseL").set(pose.leftLeg);
            shader.safeGetUniform("BodyLegPoseR").set(pose.rightLeg);
        }
    }
}

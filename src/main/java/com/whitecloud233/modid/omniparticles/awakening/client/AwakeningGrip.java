package com.whitecloud233.modid.omniparticles.awakening.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Held items are ordinary Forge item draws. Read the arm joints from the same tiny strip as
 * cast.glsl once at resource reload, rather than read the GPU back or animate a second player. */
final class AwakeningGrip {
    private static int[] strip;
    private AwakeningGrip() {}

    static void reload(ResourceProvider resources) {
        strip = null;
        var path = ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, "textures/awakening/cast_poses.png");
        try (var stream = resources.open(path); var image = NativeImage.read(stream)) {
            if (image.getWidth() == 128 && image.getHeight() == 1024) strip = image.getPixelsRGBA();
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().warn("No awakening pose strip, retaining ordinary player poses", ex);
        }
    }
    static boolean ready() { return strip != null; }

    static void draw(RenderPlayerEvent.Pre event, AbstractClientPlayer player, AwakeningCast cast, AwakeningCast.Pose pose, Vec3 offset) {
        if (player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) return;
        StudyPath route = cast.route;
        float pt = event.getPartialTick(), speed = Math.min(1, player.walkAnimation.speed(pt));
        float still = 1 - AwakeningCast.smooth((speed - .06) / .39);
        float arms = pose.amount() * (pose.action() == 0 ? .35f + .25f * still : 1);
        float legs = pose.amount() * (route == StudyPath.BIO ? 1 : still * (pose.action() == 0 ? .5f : 1));
        float size = Forms.effectiveScale(player, ClientMorphs.current(player));
        var stack = event.getPoseStack();
        stack.pushPose();
        try {
            stack.translate(offset.x, offset.y, offset.z);
            stack.mulPose(Axis.YP.rotationDegrees(-AwakeningBody.bodyYaw(player, cast, pose, pt)));
            stack.scale(size, size, -size);
            var hip = sample(route, pose, 0).mul(-legs, legs, legs);
            stack.translate(hip.x, .75 + hip.y, hip.z);
            stack.mulPose(new Quaternionf().rotationXYZ(-.13f * Math.abs(pose.swing()), -.26f * pose.swing(), 0));
            stack.mulPose(new Quaternionf().nlerp(joint(route, pose, 2), arms));
            for (int sign = -1; sign <= 1; sign += 2) {
                boolean left = sign > 0;
                var hand = left ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
                var item = hand == player.getMainArm() ? player.getMainHandItem() : player.getOffhandItem();
                if (item.isEmpty()) continue;
                float punch = Math.max(0, -sign * pose.swing());
                int column = left ? 10 : 6;
                var upper = new Quaternionf().rotationX(Mth.sin(player.walkAnimation.position(pt)*.6662f) * sign * .69f * speed)
                        .nlerp(joint(route, pose, column), arms);
                float arc = route == StudyPath.MOTION || route == StudyPath.BIO ? .85f : .28f;
                upper.nlerp(new Quaternionf().rotationY(sign * arc).rotateX(1.48f - player.getViewXRot(pt)*Mth.DEG_TO_RAD), punch);
                stack.pushPose();
                try {
                    stack.translate(sign * .375, 11./16, 0);
                    stack.mulPose(upper);
                    stack.translate(0, -5 * (1 + .09 * arms) / 16, 0);
                    stack.mulPose(new Quaternionf().nlerp(joint(route, pose, column + 2), arms * (1 - punch)));
                    stack.translate(0, -(5 + (route == StudyPath.ARMS ? 5 * punch : 0)) / 16., -.125);
                    stack.scale(1, -1, 1);
                    stack.mulPose(Axis.XP.rotationDegrees(-90));
                    stack.mulPose(Axis.YP.rotationDegrees(180));
                    var context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                    Minecraft.getInstance().getItemRenderer().renderStatic(player, item, context, left, stack,
                            event.getMultiBufferSource(), player.level(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player.getId());
                } finally { stack.popPose(); }
            }
        } finally { stack.popPose(); }
    }

    private static Quaternionf joint(StudyPath path, AwakeningCast.Pose pose, int column) {
        var v = sample(path, pose, column);
        return new Quaternionf(v.x, -v.y, -v.z, (float)Math.sqrt(Math.max(0, 1 - v.lengthSquared()))).normalize();
    }
    private static Vector3f sample(StudyPath path, AwakeningCast.Pose pose, int column) {
        int origin = path.ordinal() / 3 * 490 * 128 + path.ordinal() % 3 * 24 + column;
        int here = origin + 128 * pose.row(), prev = origin + 128 * pose.past();
        float span = column == 0 ? 32 : 2;
        var result = new Vector3f();
        for (int i = 0; i < 3; i++) result.setComponent(i, span * (Mth.lerp(pose.blend(),
                component(prev, 8 * i), component(here, 8 * i)) - .5f));
        return result;
    }
    private static float component(int index, int shift) {
        return (((strip[index] >>> shift & 255) << 8) | (strip[index + 1] >>> shift & 255)) / 65535f;
    }
}

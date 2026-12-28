package com.whitecloud233.modid.omniparticles.awakening.client;

import com.whitecloud233.modid.omniparticles.client.render.ActorView;

import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.body.ArmorAppearance;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.render.BodyCoatProfiles;
import com.whitecloud233.modid.omniparticles.client.render.ClientPassage;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.client.render.ShaderGrainMask;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.render.bedrock.BodyFxFrame;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** A cast takes over only a compatible living body. Do not draw through claims or over a disguise,
 * an existing organ pose, vehicle, native use animation or another renderer's displaced actor. */
@net.neoforged.fml.common.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class AwakeningBody {
    private static final float[] EMPTY = new float[ShaderGrainMask.WORDS];
    private static final float RAD = Mth.DEG_TO_RAD;
    private AwakeningBody() {}

    private static boolean compatible(AbstractClientPlayer p, boolean eyes) {
        if (program("body") == null || !AwakeningGrip.ready() || AwakeningReplay.showing() || !AwakeningPresentation.visible(p)
                || p.isSleeping() || p.isPassenger() || p.isFallFlying() || p.isAutoSpinAttack() || p.isUsingItem()
                || p.isVisuallySwimming() || ClientPassage.active(p)) return false;
        var state = ClientMorphs.current(p);
        if (eyes && (!state.form().equals("human") || !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty()
                || Config.FIRST_PERSON_EFFECTS.get() == Config.OwnEffects.OFF)) return false;
        if (state.style().equals("surf") || state.style().equals("spread") || state.style().equals("squeeze")) return false;
        var gear = CombatAppearance.look(p);
        return gear == null || !gear.wingOn() && !gear.haloOn() && !gear.clawOn();
    }

    @SubscribeEvent public static void drawCastBody(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer p)) return;
        var cast = AwakeningPresentation.cast(p);
        if (cast == null || !compatible(p, false) || BodyFxFrame.shadowPass()) return;
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) return;
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        if (p.distanceToSqr(eye) > 48 * 48) return;
        float pt = event.getPartialTick();
        var pose = cast.pose(AwakeningPresentation.now(pt));
        var foot = p.getPosition(pt);
        var position = cast.travel(pose, foot, p == mc.player);
        var offset = position.subtract(foot);
        var view = ActorView.fromEntityPose(event.getPoseStack().last().pose())
                .translate((float)offset.x, (float)offset.y, (float)offset.z);
        draw(p, cast, pose, view, new Matrix4f(RenderSystem.getProjectionMatrix()), eye.subtract(position),
                pt, event.getPackedLight(), false);
        if (ClientMorphs.current(p).form().equals("human")) AwakeningGrip.draw(event, p, cast, pose, offset);
        event.setCanceled(true);
    }

    private static boolean eyes(AbstractClientPlayer p) {
        var mc = Minecraft.getInstance();
        return p == mc.player && mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson()
                && mc.screen == null && !mc.options.hideGui && AwakeningPresentation.cast(p) != null && compatible(p, true);
    }

    @SubscribeEvent public static void replaceCastArm(RenderArmEvent event) {
        if (eyes(event.getPlayer())) event.setCanceled(true);
    }

    static void sleeves(RenderLevelStageEvent event, AbstractClientPlayer p, AwakeningCast cast) {
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        sleeves(p, cast, pt, new Matrix4f(event.getModelViewMatrix()),
                new Matrix4f(event.getProjectionMatrix()), event.getCamera().getPosition());
    }

    static void sleeves(AbstractClientPlayer p, AwakeningCast cast, float pt,
                        Matrix4f world, Matrix4f projection, Vec3 camera) {
        if (!eyes(p)) return;
        boolean returning = AwakeningReplay.returning() >= 0;
        var eye = returning ? camera.subtract(p.getPosition(pt)) : new Vec3(0, 1.62, 0);
        var view = translated(world, eye.reverse());
        draw(p, cast, cast.pose(AwakeningPresentation.now(pt)), view, projection,
                eye, pt, LevelRenderer.getLightColor(p.level(), p.blockPosition()), !returning);
    }

    private static void draw(AbstractClientPlayer p, AwakeningCast cast, AwakeningCast.Pose pose, Matrix4f view,
                             Matrix4f projection, Vec3 camera, float pt, int packed, boolean eyes) {
        var state = ClientMorphs.current(p);
        var profile = BodyCoatProfiles.resolve(p, state, pt);
        int form = switch (state.form()) { case "human" -> 1; case "swarm" -> 3; default -> 2; };
        int tile = profile == null ? state.style().equals("braced") ? 18 : 0 : profile.tile();
        float yaw = eyes ? p.getViewYRot(pt) : profile == null ? bodyYaw(p, cast, pose, pt) : profile.yaw();
        float pitch = Mth.clamp(p.getViewXRot(pt), -75, 75) * RAD;
        float look = eyes ? 0 : Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - yaw), -70, 70) * RAD;
        float size = eyes ? 1 : Forms.effectiveScale(p, state);
        float speed = profile == null ? Math.min(1, p.walkAnimation.speed(pt)) : profile.speed();
        float stride = profile == null ? p.walkAnimation.position(pt) * .6662f : profile.stride();
        float still = 1 - AwakeningCast.smooth((speed - .06) / .39);
        float arms = eyes || pose.action() != 0 ? 1 : .35f + .25f * still;
        float legs = eyes ? 0 : cast.route == StudyPath.BIO ? 1 : still * (pose.action() == 0 ? .5f : 1);
        float daylight = Minecraft.getInstance().level.getSkyDarken(pt);
        float light = .33f + .67f * Math.max(LightTexture.block(packed), LightTexture.sky(packed) * daylight) / 15f;
        var eye = camera.yRot(yaw * RAD).multiply(1, 1, -1);
        var fog = BodyFxFrame.fog();
        var appearance = CombatAppearance.look(p);
        var mask = appearance == null || appearance.hidden().isEmpty() ? EMPTY : ShaderGrainMask.words(appearance.hidden());
        var shader = program("body");
        view.rotateY(-yaw * RAD);
        Runnable submit = () -> {
            try (var pass = new Pass()) {
                matrices(shader, view, projection);
                shader.setSampler("Sampler0", Minecraft.getInstance().getTextureManager().getTexture(p.getSkin().texture()).getId());
                shader.setSampler("Sampler1", sheet("cast_poses"));
                shader.safeGetUniform("Claims").set(mask);
                shader.safeGetUniform("Score").set((float)cast.route.ordinal(), pose.row(), pose.past(), pose.blend());
                shader.safeGetUniform("Weights").set(arms * pose.amount(), legs * pose.amount(), pose.amount(), pose.swing());
                shader.safeGetUniform("Gait").set(pose.time(), speed, stride, size);
                shader.safeGetUniform("Look").set(pitch, look, daylight, eyes ? 1f : 0f);
                shader.safeGetUniform("Eye").set((float)eye.x, (float)eye.y, (float)eye.z, 0f);
                shader.safeGetUniform("Light").set(light, fog.start(), fog.end(), 0f);
                shader.safeGetUniform("Fog").set(fog.color());
                shader.safeGetUniform("Shape").set((float)form, tile, ElementPalette.coatCode(p), profile == null ? -1f : profile.impact());
                if (profile == null) shader.safeGetUniform("Trail").set(0f,0f,0f,0f);
                else shader.safeGetUniform("Trail").set(profile.trailX(), profile.trailZ(), profile.anchorX(), profile.anchorZ());
                shader.safeGetUniform("BodyArms").set(p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? 3f : 4f,
                        p.isModelPartShown(PlayerModelPart.LEFT_SLEEVE) ? 1f : 0f, p.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE) ? 1f : 0f);
                shader.safeGetUniform("Armor").set(armor(p, EquipmentSlot.HEAD), armor(p, EquipmentSlot.CHEST),
                        armor(p, EquipmentSlot.LEGS), armor(p, EquipmentSlot.FEET));
                shader.safeGetUniform("Tint").set(1f, .16f, .10f, p.hurtTime > 0 ? .28f : 0f);
                shader.safeGetUniform("Encode").set(AwakeningPost.encoding() ? 1f : 0f);
                AwakeningPrograms.draw(shader, eyes ? ARMS_ONLY : 1728, AwakeningPost.encoding() ? TAGGED : SOLID);
            }
        };
        if (!eyes) AwakeningPost.captureBody(p, submit);
        BodyFxFrame.world(submit);
    }

    private static float armor(AbstractClientPlayer p, EquipmentSlot slot) {
        return p.getItemBySlot(slot).getItem() instanceof ArmorItem armor ? ArmorAppearance.paletteIndex(armor.getMaterial()) : 0;
    }

    static Matrix4f translated(Matrix4f view, Vec3 delta) {
        return new Matrix4f(view).translate((float)delta.x, (float)delta.y, (float)delta.z);
    }

    static float bodyYaw(AbstractClientPlayer p, AwakeningCast cast, AwakeningCast.Pose pose, float pt) {
        float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
        if (pose.action() == 0) return yaw;
        return Mth.rotLerp(AwakeningCast.smooth(pose.age() / .12) * pose.amount(), yaw, cast.heading);
    }

    // Shoulder, back, side and crown of the original attachment sockets, in model pixels.
    private static final float[][] SOCKETS = {
            {21.4f,2.8f,7.2f,28}, {12,7.8f,8,21}, {13,4,7,23}, {1.8f,1,4,15}, {2.2f,1.5f,1.6f,17},
            {7.5f,5.5f,5.5f,17}, {17,.5f,6,23}, {4.2f,2,3.5f,16}, {14,3,6,20}, {17,-1,6,24},
            {17,2,1,23}, {1.6f,1,2,14}, {13,1.8f,4,18}, {4,2,5,15}, {8.5f,6,6,18}, {15,2,3,22}, {3,4,4,16}
    };
    private static final int[] TILES = {1,5,4,6,7,8,3,9,10,11,12,13,8,8,8,14,15,16,1,8,8};

    static void sign(AbstractClientPlayer p, AwakeningCast cast, Matrix4f view, Matrix4f projection, float pt) {
        var shader = program("sign");
        if (shader == null) return;
        var state = ClientMorphs.current(p);
        var profile = BodyCoatProfiles.resolve(p, state, pt);
        boolean human = state.form().equals("human");
        int socket = human ? 0 : state.form().equals("swarm") ? 2 : state.form().equals("puddle") ? 3
                : TILES[profile == null ? 0 : profile.tile()];
        float yaw = profile == null ? Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) : profile.yaw();
        int status = 0;
        float age = 99;
        if (cast.route == StudyPath.ARMS && p.hurtTime > 0) {
            status = p.getHurtDir() > 0 ? 2 : 1;
            age = (10 - p.hurtTime + pt) / 20f;
        } else if (cast.route == StudyPath.MOTION) age = (p.level().getGameTime() - state.since() + pt) / 20f;
        else if (p == Minecraft.getInstance().player) {
            if (cast.route == StudyPath.CRAFT && !StudyView.data().getList("devices", Tag.TAG_COMPOUND).isEmpty()) status = 1;
            if (cast.route == StudyPath.BIO) {
                var traits = StudyView.data().getList("organs", Tag.TAG_STRING);
                if (!traits.isEmpty()) status = switch (traits.getString(0)) {
                    case "glide" -> 1; case "swim" -> 2; case "leap" -> 3; default -> 0;
                };
            }
        }
        matrices(shader, view.rotateY(-yaw * RAD), projection);
        shader.safeGetUniform("Sign").set((float)cast.route.ordinal(), age, status, (float)(AwakeningPresentation.now(pt) / 20. % 600));
        shader.safeGetUniform("Sockets").set(SOCKETS[socket]);
        shader.safeGetUniform("Gait").set(Forms.effectiveScale(p, state), Math.min(1, p.walkAnimation.speed(pt)),
                p.walkAnimation.position(pt) * .6662f, human ? 1f : 0f);
        AwakeningPrograms.draw(shader, 52, SOLID);
    }
}

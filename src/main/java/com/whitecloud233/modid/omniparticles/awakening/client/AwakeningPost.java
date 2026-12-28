package com.whitecloud233.modid.omniparticles.awakening.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.joml.Matrix4f;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** One private pass for the viewer. Other players draw regular materials and never take over the lens. */
final class AwakeningPost {
    static final String[] PROGRAMS = {"glow_stage", "glow_rite", "glow_down", "glow_up", "post_light",
            "post_stage", "post_field", "post_idle", "post_rite", "post_rite_idle"};
    private static final AwakeningTargets TARGETS = new AwakeningTargets();
    private static Frame pending;
    private static Runnable body;
    private static boolean encoding, failed, allocated;

    private AwakeningPost() {}

    private record Frame(AbstractClientPlayer owner, AwakeningCast cast, Matrix4f projection, float opacity,
                         AwakeningLighting cue, boolean recorded, Runnable geometry, Runnable fallback) {}

    static boolean encoding() { return encoding; }
    static boolean active() { return allocated && !failed; }

    static boolean enabled(AbstractClientPlayer owner) {
        var mc = Minecraft.getInstance();
        return !failed && owner == mc.player && mc.getCameraEntity() == owner && !LayoutPrefs.lowAwakeningDetail()
                && !AwakeningReplay.showing() && !owner.isSpectator();
    }

    /** Keep the original body in the level's depth pass. Reapply its material only to the private scene. */
    static void captureBody(AbstractClientPlayer owner, Runnable tagged) {
        if (!encoding && enabled(owner)) body = tagged;
    }

    static boolean submit(AbstractClientPlayer owner, AwakeningCast cast, Matrix4f projection, float opacity,
                          AwakeningLighting cue, boolean recorded, Runnable geometry, Runnable fallback) {
        if (!enabled(owner) || program("project") == null || program(cast.rite() ? "glow_rite" : "glow_stage") == null
                || program("glow_up") == null || program("glow_down") == null
                || program(composite(cast.rite(), recorded, cue.idle())) == null
                || recorded && !cue.idle() && program("post_light") == null) return false;
        pending = new Frame(owner, cast, projection, opacity, cue, recorded, geometry, fallback);
        return true;
    }

    static void finish() {
        var frame = pending;
        var playerBody = body;
        pending = null;
        body = null;
        if (frame == null) {
            if (allocated) dispose();
            return;
        }
        var mc = Minecraft.getInstance();
        if (frame.owner != mc.player || AwakeningPresentation.cast(frame.owner) != frame.cast) return;
        var main = mc.getMainRenderTarget();
        if (main.getDepthTextureId() <= 0 || main.viewWidth < 1 || main.viewHeight < 1) {
            frame.fallback.run();
            return;
        }
        try (var pass = new Pass(); var bind = new AwakeningTheatre.TargetScope()) {
            allocated = true;
            var scene = TARGETS.capture(main);
            encoding = true;
            try {
                if (playerBody != null && !frame.recorded) playerBody.run();
                frame.geometry.run();
            } finally {
                encoding = false;
            }
            RenderSystem.disableDepthTest();
            boolean idle = frame.cue.idle(), rite = frame.cast.rite();
            RenderTarget glow = TARGETS.bloom(rite, idle);
            if (frame.recorded && !idle) {
                var lit = TARGETS.lighting();
                lit.bindWrite(true);
                apply("post_light", frame, glow, scene, false);
                glow = lit;
            }
            main.bindWrite(true);
            apply(composite(rite, frame.recorded, idle), frame, glow, scene, true);
        } catch (RuntimeException failure) {
            failed = true;
            LogUtils.getLogger().warn("Awakening post-processing disabled until resource reload", failure);
            dispose();
            frame.fallback.run();
        }
    }

    private static String composite(boolean rite, boolean recorded, boolean idle) {
        if (rite) return idle ? "post_rite_idle" : "post_rite";
        return idle ? "post_idle" : recorded ? "post_stage" : "post_field";
    }

    private static void apply(String name, Frame frame, RenderTarget glow, RenderTarget scene, boolean last) {
        var shader = program(name);
        shader.setSampler("Sampler0", glow.getColorTextureId());
        shader.setSampler("Sampler1", scene.getColorTextureId());
        shader.setSampler("Sampler2", scene.getDepthTextureId());
        if (frame.cue.idle()) shader.setSampler("Sampler3", TARGETS.tight().getColorTextureId());
        frame.cue.apply(shader, frame.projection);
        if (last) shader.safeGetUniform("Opacity").set(frame.opacity);
        draw(shader, 1, last && frame.opacity < 1f ? OVERLAY : REPLACE);
    }

    private static void dispose() {
        if (!allocated) return;
        try (var pass = new Pass(); var bind = new AwakeningTheatre.TargetScope()) { TARGETS.close(); }
        allocated = false;
    }

    static void release() {
        pending = null;
        body = null;
        encoding = failed = false;
        dispose();
    }
}

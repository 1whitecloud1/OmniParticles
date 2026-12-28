package com.whitecloud233.modid.omniparticles.awakening.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** One private, size-capped colour/depth pair. The camera and film projection are entirely
 * in the shaders, so neither the main depth buffer nor the real-world camera is repurposed. */
final class AwakeningTheatre {
    private static TextureTarget target;
    private static String recording;
    private static int lastRow = -1;

    private AwakeningTheatre() {}

    private static boolean recorded(StudyPath path) {
        return path == StudyPath.ARMS || path == StudyPath.MOTION || path == StudyPath.LAW;
    }
    private static ShaderInstance material(StudyPath path) {
        return program(recorded(path) ? "stage" : "film_" + path.id());
    }
    static boolean ready(StudyPath path) { return material(path) != null && program("project") != null; }

    static void render(LocalPlayer owner, StudyPath route, int row, boolean water, float opacity) {
        var mc = Minecraft.getInstance();
        var main = mc.getMainRenderTarget();
        int cap = LayoutPrefs.lowAwakeningDetail() ? 360 : 720;
        double ratio = Math.min(1., Math.min(cap * 16. / 9 / main.viewWidth, (double)cap / main.viewHeight));
        int width = Math.max(1, (int)Math.round(main.viewWidth * ratio));
        int height = Math.max(1, (int)Math.round(main.viewHeight * ratio));
        try (var pass = new Pass()) {
            if (target == null || lastRow != row || target.width != width || target.height != height) {
                try (var bind = new TargetScope()) {
                    RenderSystem.depthMask(true);
                    if (target == null) target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                    else if (target.width != width || target.height != height) target.resize(width, height, Minecraft.ON_OSX);
                    target.setClearColor(.006f, .009f, .024f, 1f);
                    target.clear(Minecraft.ON_OSX);
                    target.bindWrite(true);
                    var shader = material(route);
                    boolean classic = recorded(route);
                    if (classic) recording = "stage_" + route.id();
                    shader.setSampler("Sampler0", sheet(classic ? recording : "rite_" + route.id()));
                    shader.setSampler("Sampler1", classic ? sheet("stage_luma") : mc.getTextureManager().getTexture(owner.getSkinTextureLocation()).getId());
                    if (classic) shader.setSampler("Sampler2", sheet("stage_cloud"));
                    shader.safeGetUniform("Scene").set((float)row, height / (float)width, (float)route.ordinal() + 1, water ? 1f : 0f);
                    layer(shader, 0, 1, SOLID); // authored sky
                    if (classic) shader.setSampler("Sampler1", mc.getTextureManager().getTexture(owner.getSkinTextureLocation()).getId());
                    if (classic) {
                        layer(shader, 2, 896, SOLID); // recorded setting
                        layer(shader, 3, 336, SOLID); // hand relics
                        layer(shader, 4, route == StudyPath.ARMS ? 1728 : 640, GLOW);
                        if (route == StudyPath.ARMS) layer(shader, 5, 928, GLOW);
                        AwakeningParticles.opening(route, row, width, height);
                        layer(shader, 1, 1728, SOLID);
                    } else {
                        layer(shader, 1, route == StudyPath.ECHO && water ? 1728 : 864, SOLID);
                        layer(shader, 2, 1728, SOLID);
                        if (route != StudyPath.ECHO || water) layer(shader, 3, 1728, SOLID);
                        if (route != StudyPath.CRAFT) layer(shader, 4, route == StudyPath.BIO ? 384 : 1728, SOLID);
                        layer(shader, 5, 1728, GLOW);
                    }
                    lastRow = row;
                }
            }
            var project = program("project");
            RenderSystem.disableDepthTest();
            project.setSampler("Sampler0", target.getColorTextureId());
            project.safeGetUniform("Opacity").set(Math.max(0, opacity));
            draw(project, 1, OVERLAY);
        }
    }

    private static void layer(ShaderInstance material, int index, int cells, int blend) {
        material.safeGetUniform("Layer").set((float)index);
        draw(material, cells, blend);
    }

    static void release() {
        lastRow = -1;
        if (target != null) {
            try (var bind = new TargetScope()) { target.destroyBuffers(); }
            target = null;
        }
        if (recording != null) {
            forget(recording);
            recording = null;
        }
    }

    /** TextureTarget creation, resize and destruction also change the active FBO. */
    static final class TargetScope implements AutoCloseable {
        final int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        final int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        final int[] viewport = new int[4];
        final float[] color = new float[4];
        TargetScope() {
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, color);
        }
        @Override public void close() {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.clearColor(color[0], color[1], color[2], color[3]);
        }
    }
}

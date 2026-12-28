package com.whitecloud233.modid.omniparticles.awakening.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import static com.whitecloud233.modid.omniparticles.awakening.client.AwakeningPrograms.*;

/** Render-thread scratch space. The only full-size depth attachment is a private copy of the world. */
final class AwakeningTargets implements AutoCloseable {
    private static final int LEVELS = 6;
    private final TextureTarget[] down = new TextureTarget[LEVELS];
    private final TextureTarget[] up = new TextureTarget[LEVELS - 1];
    private TextureTarget scene;
    private TextureTarget light;

    TextureTarget capture(RenderTarget main) {
        int width = main.viewWidth, height = main.viewHeight;
        if (scene != null && (scene.width != width || scene.height != height
                || scene.isStencilEnabled() != main.isStencilEnabled())) close();
        if (scene == null) {
            scene = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            if (main.isStencilEnabled()) scene.enableStencil();
        }
        scene.copyDepthFrom(main);
        scene.bindWrite(true);
        // The incoming alpha is not a radiance tag. Normalize it without modifying the world's own depth.
        RenderSystem.disableDepthTest();
        var copy = program("project");
        copy.setSampler("Sampler0", main.getColorTextureId());
        copy.safeGetUniform("Opacity").set(1f);
        draw(copy, 1, REPLACE);
        RenderSystem.enableDepthTest();
        return scene;
    }

    TextureTarget lighting() {
        if (light == null) light = color(0);
        return light;
    }

    private TextureTarget color(int level) {
        var target = new TextureTarget(Math.max(1, scene.width >> level), Math.max(1, scene.height >> level),
                false, Minecraft.ON_OSX);
        target.setFilterMode(GL11.GL_LINEAR);
        return target;
    }

    TextureTarget tight() { return down[0]; }

    TextureTarget bloom(boolean rite, boolean idle) {
        var previous = scene;
        int stride = idle ? 2 : 1;
        int last = idle ? 4 : LEVELS - 1;
        for (int i = 0; i <= last; i += stride) {
            if (down[i] == null) down[i] = color(i + 1);
            String name = i != 0 ? "glow_down" : rite ? "glow_rite" : "glow_stage";
            float scale = idle && i != 0 ? (i == last ? 3f : 1.5f) : 1f;
            previous = blur(name, previous, null, down[i], scale);
        }
        // On quiet frames the narrowest layer is folded directly into the composite.
        for (int i = last - stride; i >= (idle ? 2 : 0); i -= stride) {
            if (up[i] == null) up[i] = color(i + 1);
            previous = blur("glow_up", previous, down[i], up[i], idle ? 1.5f : 1f);
        }
        return previous;
    }

    private static TextureTarget blur(String name, TextureTarget input, TextureTarget narrow,
                                      TextureTarget target, float spread) {
        var shader = program(name);
        target.bindWrite(true);
        shader.setSampler("Sampler0", input.getColorTextureId());
        if (narrow != null) shader.setSampler("Sampler1", narrow.getColorTextureId());
        shader.safeGetUniform("SourceSize").set((float)input.width, input.height, spread, 0f);
        draw(shader, 1, REPLACE);
        return target;
    }

    @Override public void close() {
        if (scene != null) scene.destroyBuffers();
        if (light != null) light.destroyBuffers();
        scene = light = null;
        destroy(down);
        destroy(up);
    }

    private static void destroy(TextureTarget[] targets) {
        for (int i = 0; i < targets.length; ++i) {
            if (targets[i] != null) targets[i].destroyBuffers();
            targets[i] = null;
        }
    }
}

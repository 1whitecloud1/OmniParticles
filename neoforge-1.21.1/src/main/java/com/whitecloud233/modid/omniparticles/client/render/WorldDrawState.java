package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * Restores the render state local to one authored mesh draw, even on failure.
 * Draw callers choose their depth/blend policy and the samplers they touch.
 * The outer Oculus pass still owns framebuffer bindings, viewport and GL texture bindings.
 */
final class WorldDrawState implements AutoCloseable {
    private final int[] slots;
    private final int[] textures;
    private final boolean restoreDepthFunction;
    private final int depthFunction;
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);

    static WorldDrawState capture(boolean restoreDepthFunction, int... slots) {
        return new WorldDrawState(restoreDepthFunction, slots);
    }

    private WorldDrawState(boolean restoreDepthFunction, int[] slots) {
        this.restoreDepthFunction = restoreDepthFunction;
        depthFunction = restoreDepthFunction ? GL11.glGetInteger(GL11.GL_DEPTH_FUNC) : 0;
        this.slots = slots;
        textures = new int[slots.length];
        for (int i = 0; i < slots.length; i++) textures[i] = RenderSystem.getShaderTexture(slots[i]);
    }

    @Override public void close() {
        VertexBuffer.unbind();
        for (int i = 0; i < slots.length; i++) RenderSystem.setShaderTexture(slots[i], textures[i]);
        if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        if (restoreDepthFunction) RenderSystem.depthFunc(depthFunction);
        RenderSystem.depthMask(depthWrite);
        RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
        if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
    }
}

package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.modid.omniparticles.mixin.SkillBlendModeAccessor;
import org.lwjgl.opengl.*;

/** Restore only the state the isolated final-target draw can change. No color-mask overrides. */
final class SkillFxGlState implements AutoCloseable {
    private final int drawFbo=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    private final int readFbo=GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    private final int program=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
    private final int vao=GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
    private final int arrayBuffer=GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
    private final int[] viewport=new int[4];
    private final boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean depthMask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int depthFunc=GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean blend=GL11.glIsEnabled(GL11.GL_BLEND);
    private final int srcRgb=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int dstRgb=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int srcAlpha=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int dstAlpha=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final int equationRgb=GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
    private final int equationAlpha=GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
    private final BlendMode lastBlend=SkillBlendModeAccessor.omni$getLastApplied();
    private final int activeTexture=GlStateManager._getActiveTexture();
    private final int[] textures=new int[4];

    SkillFxGlState() {
        GL11.glGetIntegerv(GL11.GL_VIEWPORT,viewport);
        for(int i=0;i<textures.length;i++) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0+i);
            textures[i]=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        RenderSystem.activeTexture(activeTexture);
        // Our first shader should apply its own mode, even if the last applied mode is cached.
        SkillBlendModeAccessor.omni$setLastApplied(null);
    }

    @Override public void close() {
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,drawFbo);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,readFbo);
        RenderSystem.viewport(viewport[0],viewport[1],viewport[2],viewport[3]);
        RenderSystem.depthMask(depthMask);
        RenderSystem.depthFunc(depthFunc);
        if(depth)RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        if(cull)RenderSystem.enableCull(); else RenderSystem.disableCull();
        GL20.glBlendEquationSeparate(equationRgb,equationAlpha);
        RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcAlpha,dstAlpha);
        if(blend)RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        SkillBlendModeAccessor.omni$setLastApplied(lastBlend);
        for(int i=0;i<textures.length;i++) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0+i);
            RenderSystem.bindTexture(textures[i]);
        }
        RenderSystem.activeTexture(activeTexture);
        GlStateManager._glBindVertexArray(vao);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER,arrayBuffer);
        GlStateManager._glUseProgram(program);
    }
}

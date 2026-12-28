package com.whitecloud233.modid.omniparticles.awakening.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.mixin.SkillBlendModeAccessor;
import com.whitecloud233.modid.omniparticles.render.bedrock.ParticleUvMesh;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

/** Isolated materials. All share the Forge port's numbered face mesh, not the general skill dispatcher. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class AwakeningPrograms {
    private static final Map<String, ShaderInstance> SHADERS = new HashMap<>();
    private static final Map<Integer, VertexBuffer> MESHES = new HashMap<>();
    private static final Map<String, ResourceLocation> SHEETS = new HashMap<>();
    static final int ARMS_ONLY = -1;
    static final int SOLID = 0, GLOW = 1, OVERLAY = 2, TAGGED = 3, REPLACE = 4;

    private AwakeningPrograms() {}

    @SubscribeEvent public static void registerAwakeningPrograms(RegisterShadersEvent event) {
        AwakeningReplay.clear();
        release();
        SHADERS.clear();
        AwakeningGrip.reload(event.getResourceProvider());
        for (String id : new String[]{"body", "sign", "pulse", "stage", "project"}) register(event, id);
        for (String id : AwakeningPost.PROGRAMS) register(event, id);
        for (String id : new String[]{"arena", "stars", "swarm", "eclipse"}) register(event, id);
        for (var path : StudyPath.values()) {
            register(event, "field_" + path.id());
            if (path == StudyPath.CRAFT || path == StudyPath.BIO || path == StudyPath.ECHO)
                register(event, "film_" + path.id());
        }
    }

    private static void register(RegisterShadersEvent event, String id) {
        try {
            var shader = new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, "awakening/" + id),
                    DefaultVertexFormat.POSITION_TEX);
            event.registerShader(shader, linked -> {
                if (GL20.glGetProgrami(linked.getId(), GL20.GL_LINK_STATUS) == GL11.GL_TRUE) SHADERS.put(id, linked);
                else LogUtils.getLogger().error("Awakening material did not link: {}", id);
            });
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().error("Cannot load awakening material {}", id, ex);
        }
    }

    static ShaderInstance program(String name) { return SHADERS.get(name); }

    static int sheet(String name) {
        var key = SHEETS.computeIfAbsent(name, id -> ResourceLocation.fromNamespaceAndPath(
                Omniparticles.MODID, "textures/awakening/" + id + ".png"));
        return Minecraft.getInstance().getTextureManager().getTexture(key).getId();
    }

    static void forget(String name) {
        var key = SHEETS.remove(name);
        if (key != null) Minecraft.getInstance().getTextureManager().release(key);
    }

    static void release() {
        AwakeningPost.release();
        MESHES.values().forEach(VertexBuffer::close);
        MESHES.clear();
        SHEETS.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        SHEETS.clear();
    }

    /** Each mesh size is a fixed call-site constant: never allocate per mark, owner or frame. */
    static void draw(ShaderInstance shader, int cells, int blend) {
        var mesh = MESHES.computeIfAbsent(cells, n -> n == ARMS_ONLY ? ParticleUvMesh.upload(832, 1216)
                : ParticleUvMesh.upload(0, n));
        mesh.bind();
        shader.apply();
        try {
            RenderSystem.depthMask(blend == SOLID || blend == TAGGED);
            if (blend == TAGGED || blend == REPLACE) RenderSystem.disableBlend();
            else {
                RenderSystem.enableBlend();
                if (blend == GLOW) RenderSystem.blendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE);
                else if (blend == OVERLAY) RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
                else RenderSystem.defaultBlendFunc();
            }
            mesh.draw();
        } finally {
            shader.clear();
        }
    }

    static void matrices(ShaderInstance shader, Matrix4f view, Matrix4f projection) {
        shader.safeGetUniform("View").set(view);
        shader.safeGetUniform("Projection").set(projection);
    }

    /** One guard per body or batch. No changes to the active game shader, player model or camera. */
    static final class Pass implements AutoCloseable {
        private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        private final boolean write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        private final int function = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        private final int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        private final int activeTexture = GlStateManager._getActiveTexture();
        private final int[] textures = new int[4];
        private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        private final int vao = GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_VERTEX_ARRAY_BINDING);
        private final int arrayBuffer = GL11.glGetInteger(org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER_BINDING);
        private final com.mojang.blaze3d.shaders.BlendMode cached = SkillBlendModeAccessor.omni$getLastApplied();

        Pass() {
            for (int slot = 0; slot < textures.length; ++slot) {
                RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0 + slot);
                textures[slot] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
            SkillBlendModeAccessor.omni$setLastApplied(null);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableCull();
        }

        @Override public void close() {
            VertexBuffer.unbind();
            RenderSystem.depthFunc(function);
            RenderSystem.depthMask(write);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            SkillBlendModeAccessor.omni$setLastApplied(cached);
            for (int slot = 0; slot < textures.length; ++slot) {
                RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0 + slot);
                RenderSystem.bindTexture(textures[slot]);
            }
            RenderSystem.activeTexture(activeTexture);
            GlStateManager._glBindVertexArray(vao);
            GlStateManager._glBindBuffer(org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER, arrayBuffer);
            GlStateManager._glUseProgram(program);
        }
    }
}

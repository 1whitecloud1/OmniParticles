package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

/** Bedrock face-slot UV stream. Each render route retains ownership of its mesh. */
public final class ParticleUvMesh {
    private static final int FACES_PER_CELL = 6;
    private static final int COLUMNS = 128;
    private static final int CELL_PITCH = 8;
    private static final float ATLAS_SIZE = 1024f;
    private static final float FIRST_TEXEL_CENTER = 1.5f;
    private static final float FACE_SPAN = 5f / ATLAS_SIZE;

    private ParticleUvMesh() {}

    /** Global cell indexes, with an exclusive end; the vertex shader decodes identity from UV. */
    public static VertexBuffer upload(int startCell, int endCell) {
        int start = startCell * FACES_PER_CELL;
        int end = endCell * FACES_PER_CELL;
        var builder = new BufferBuilder((end - start) * 4 * DefaultVertexFormat.POSITION_TEX.getVertexSize());
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int slot = start; slot < end; slot++) {
            float u = (slot % COLUMNS * CELL_PITCH + FIRST_TEXEL_CENTER) / ATLAS_SIZE;
            float v = (slot / COLUMNS * CELL_PITCH + FIRST_TEXEL_CENTER) / ATLAS_SIZE;
            float x = u + FACE_SPAN, y = v + FACE_SPAN;
            builder.vertex(0, 0, 0).uv(u, v).endVertex();
            builder.vertex(0, 0, 0).uv(x, v).endVertex();
            builder.vertex(0, 0, 0).uv(x, y).endVertex();
            builder.vertex(0, 0, 0).uv(u, y).endVertex();
        }
        var mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        try {
            mesh.bind();
            mesh.upload(builder.end());
            return mesh;
        } catch (RuntimeException | Error failed) {
            mesh.close();
            throw failed;
        } finally {
            VertexBuffer.unbind();
        }
    }
}

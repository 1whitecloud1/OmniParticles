package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.ParticleUvMesh;
import com.mojang.blaze3d.vertex.VertexBuffer;
import org.joml.Matrix4f;

/** Source face-slot stream and the Bedrock model-pixel to Forge entity matrix. */
final class BodyCoatGeometry {
    static final int CELLS=1728;
    private static VertexBuffer body;
    private BodyCoatGeometry() {}

    static Matrix4f modelFromRaw(float yaw) {
        // Shader raw=(-model.x, 24-model.y, model.z, 1). The actor anchor
        // is the feet; source front -Z must face Java +Z at yaw zero.
        return new Matrix4f().rotateY((float)Math.toRadians(-yaw))
                .scale(-1f/16,-1f/16,-1f/16).translate(0,-24,0);
    }

    static VertexBuffer mesh() {
        if(body!=null) return body;
        return body=ParticleUvMesh.upload(0,CELLS);
    }
}

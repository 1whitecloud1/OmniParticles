package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class GrainMesh {
    static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(Omniparticles.MODID, "textures/grains/white.png");
    // Faces: -Z, +Z, -X, +X, -Y, +Y in model space.
    private static final byte[][][] QUADS = {
            {{1,-1,-1},{-1,-1,-1},{-1,1,-1},{1,1,-1}},
            {{-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}},
            {{-1,-1,-1},{-1,-1,1},{-1,1,1},{-1,1,-1}},
            {{1,-1,1},{1,-1,-1},{1,1,-1},{1,1,1}},
            {{1,-1,1},{-1,-1,1},{-1,-1,-1},{1,-1,-1}},
            {{1,1,-1},{-1,1,-1},{-1,1,1},{1,1,1}}
    };
    private static final byte[][] NORMAL = {{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,-1,0},{0,1,0}};

    private GrainMesh() {}

    static void solid(VertexConsumer v, PoseStack.Pose pose, float x, float y, float z, float hx, float hy,
                      float hz, int color, int alpha, int light) {
        for (int face=0; face < 6; face++) {
            face(v, pose, x, y, z, hx, hy, hz, face, .5f, .5f, color, alpha, light);
        }
    }

    static void face(VertexConsumer v, PoseStack.Pose pose, float x, float y, float z, float hx, float hy,
                     float hz, int face, float u, float t, int color, int alpha, int light) {
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        byte[] normal = NORMAL[face];
        for (byte[] signs : QUADS[face]) {
            v.addVertex(pose, x+signs[0]*hx, y+signs[1]*hy, z+signs[2]*hz)
                    .setColor(r,g,b,alpha).setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose,normal[0],normal[1],normal[2]);
        }
    }

    static int mix(int a, int b, float amount) {
        if (b < 0) return a;
        int r = (int) ((a >> 16 & 255)*(1f-amount)+(b >> 16 & 255)*amount);
        int g = (int) ((a >> 8 & 255)*(1f-amount)+(b >> 8 & 255)*amount);
        int l = (int) ((a & 255)*(1f-amount)+(b & 255)*amount);
        return (r << 16) | (g << 8) | l;
    }
}

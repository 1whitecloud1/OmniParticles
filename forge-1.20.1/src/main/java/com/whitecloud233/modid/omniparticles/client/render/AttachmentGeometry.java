package com.whitecloud233.modid.omniparticles.client.render;

import com.whitecloud233.modid.omniparticles.render.bedrock.ParticleUvMesh;
import com.mojang.blaze3d.vertex.VertexBuffer;

/** Disjoint original global UV slot ranges. Draw only an equipped organ, not 3 overlapping 1728-cell meshes. */
final class AttachmentGeometry {
    private static final int[] LIMIT={0,466,814,1600};
    private static final VertexBuffer[] PARTS=new VertexBuffer[3];
    private AttachmentGeometry(){}
    static VertexBuffer mesh(int lane){
        if(PARTS[lane]!=null)return PARTS[lane];
        return PARTS[lane]=ParticleUvMesh.upload(LIMIT[lane],LIMIT[lane+1]);
    }
}

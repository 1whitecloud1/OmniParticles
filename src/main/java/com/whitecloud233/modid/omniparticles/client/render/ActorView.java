package com.whitecloud233.modid.omniparticles.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;

/** Model-view for manually submitted entity meshes: 1.21 native PoseStack contains only actor transforms. */
public final class ActorView {
    private ActorView() {}

    public static Matrix4f fromEntityPose(Matrix4f pose) {
        return new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose);
    }
}

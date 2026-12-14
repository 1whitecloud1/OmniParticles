package com.whitecloud233.modid.omniparticles.render.bedrock;

import com.mojang.blaze3d.systems.RenderSystem;

/** Submit an authored world model now or to the same-frame post-composite body pass. */
public final class BodyFxFrame {
    private BodyFxFrame() {}

    /** True only during an identified shadow pass of an enabled Oculus shader pack.
     * Renderers must ask before capturing or marking an actor as drawn. */
    public static boolean shadowPass() {
        return OculusPack.activeShadowPass();
    }

    public static void world(Runnable draw) {
        if(!SkillFxFrame.deferBody(draw))draw.run();
    }

    /** Fog must come from submissions, not Oculus's final composite state. */
    public record Fog(float start,float end,float[] color) {}

    public static Fog fog() {
        return new Fog(RenderSystem.getShaderFogStart(),RenderSystem.getShaderFogEnd(),
                RenderSystem.getShaderFogColor().clone());
    }
}

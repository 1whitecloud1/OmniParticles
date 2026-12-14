package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.ArmLayoutChecks;
import com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.LoggerFactory;

/** GPU comparison plus an actual third-person body draw in an isolated world. */
public final class SlimArmsSteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniSlimArmsQA");
    private static CameraType camera;
    private static int checked;
    private static long initialDraws;

    private SlimArmsSteps() {}

    public static void step(Minecraft mc, int tick) {
        if (tick == 0) {
            camera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            initialDraws = MorphRenderer.bodyShaderDraws(mc.player);
            if (!BodyCoatRenderer.linked()) throw new IllegalStateException("Production particle body shader not linked");
            OmniInput.send("select_base_form", "human", Phase.TAP);
        }
        if (tick == 52) {
            long draws = MorphRenderer.bodyShaderDraws(mc.player) - initialDraws;
            String model = mc.player.getSkin().model().id();
            String form = ClientMorphs.current(mc.player).form();
            if (!form.equals("human") || draws <= 0) {
                throw new IllegalStateException("Humanoid shader not drawn: form=" + form + ", draws=" + draws);
            }
            checked = ArmLayoutChecks.verify();
            if (checked <= 0) throw new IllegalStateException("No Slim/Classic arm geometry checked");
            String world = mc.getSingleplayerServer().getWorldData().getLevelName();
            Screenshot.grab(mc.gameDirectory, world + "-arms-" + model + ".png", mc.getMainRenderTarget(),
                    result -> LOG.info("OMNI_SLIM_ARMS_SCREEN {}", result.getString()));
            LOG.info("OMNI_SLIM_ARMS_RESULT gpuArmChecks={} actualDraws={} actualProfile={} pass=true",
                    checked, draws, model);
        }
        if (tick == 90) {
            OmniInput.send("restore", "", Phase.TAP);
            if (camera != null) mc.options.setCameraType(camera);
        }
    }
}

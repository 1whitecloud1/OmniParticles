package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningLensProbe;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningReplay;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;
import static com.whitecloud233.modid.omniparticles.qa.AwakeningSteps.server;

/** First-person cuts, real camera return, finish contacts and uninterrupted menu-length takes. */
public final class AwakeningLensSteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniLensQA");
    private static final int START = 28, SPAN = 300;
    static final int TICKS = START + 6 * SPAN + 12;
    private static int checks, failures, fov;
    private static boolean stage, follow, travel, live, preview;
    private static double first, returned, replayStart, replayEnd;
    private static int windupStart, contact, thaw, recovered;
    private static String detail, intro, effects;
    private static CameraType camera;

    private AwakeningLensSteps() {}

    public static boolean captureAt(int tick) {
        if (tick < START || tick >= START + SPAN * 6) return false;
        int t = (tick - START) % SPAN;
        return switch (t) {
            case 27, 38, 45, 52, 71, 77, 91, 107, 119, 122, 124, 126, 129, 130, 131,
                 134, 136, 140, 141, 143, 150, 160, 168, 174, 200, 217, 231, 256 -> true;
            default -> false;
        };
    }

    private static void check(String route, String name, boolean pass, Object result) {
        checks++;
        if (!pass) failures++;
        LOG.info("OMNI_LENS_CHECK path={} test={} pass={} value={}", route, name, pass, result);
    }

    public static void step(Minecraft mc, int tick) {
        if (tick == 0) {
            server(mc, AwakeningSteps::prepare);
            camera = mc.options.getCameraType();
            fov = mc.options.fov().get();
            intro = Config.device("hide_awakening_intro");
            detail = Config.device("awake_detail");
            effects = Config.device("own_fx");
            Config.device("hide_awakening_intro", "false");
            Config.device("awake_detail", "high");
            Config.device("own_fx", "full");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (tick == 15) check("all", "linked-materials", AwakeningLensProbe.ready(), 28);
        if (tick < START) return;
        int index = (tick - START) / SPAN, t = (tick - START) % SPAN;
        if (index >= StudyPath.IDS.size()) {
            if (t == 0) {
                Config.device("hide_awakening_intro", intro);
                Config.device("awake_detail", detail);
                Config.device("own_fx", effects);
                mc.options.setCameraType(camera);
                LOG.info("OMNI_LENS_SUMMARY routes=6 checks={} failures={}", checks, failures);
            }
            return;
        }
        String id = StudyPath.IDS.get(index);
        double now = System.nanoTime() / 1.e9;
        boolean on = AwakeningLensProbe.film(), returning = AwakeningLensProbe.follow() >= 0;
        var view = mc.gameRenderer.getMainCamera();
        if (t > 17 && t < 96) {
            if (on && !stage) first = now;
            stage |= on;
            follow |= returning;
            travel |= returning && view.getPosition().distanceToSqr(mc.player.getEyePosition()) > .15;
            live |= !on && AwakeningLensProbe.compositing();
            if (stage && !on && !returning && returned == 0) returned = now;
        }
        if (t > 114 && t < 178) {
            var sample = AwakeningLensProbe.finish();
            if (sample != null) {
                if (windupStart < 0) windupStart = t - sample.ageTicks();
                if (sample.row() == 342 && AwakeningLensProbe.compositing()) contact = t;
                if (sample.row() == 357) thaw = t;
            } else if (windupStart >= 0 && recovered < 0) {
                recovered = t;
            }
        }
        if (t > 188) {
            if (on && !preview) replayStart = now;
            preview |= on;
            if (!on && preview && replayEnd == 0) replayEnd = now;
        }
        switch (t) {
            case 0 -> {
                stage = follow = travel = live = preview = false;
                first = returned = replayStart = replayEnd = 0;
                windupStart = contact = thaw = recovered = -1;
                server(mc, p -> AwakeningSteps.fixture(p, id));
            }
            case 8 -> OmniInput.send("select_base_form", "human", Phase.TAP);
            case 17 -> OmniInput.send("awaken", "", Phase.TAP);
            case 91 -> {
                if (index < 3) {
                    int brightness = AwakeningLensProbe.skyBrightness();
                    check(id, "sky-decoded", brightness > 34, brightness);
                }
            }
            case 95 -> {
                check(id, "stage", stage && StudyView.casting(), stage);
                check(id, "handoff", follow && travel, travel);
                check(id, "duration", Math.abs(returned - first - AwakeningLensProbe.duration(id, false)) < .25, returned - first);
                check(id, "eye-restored", view.getPosition().distanceToSqr(mc.player.getEyePosition()) < .02
                        && Math.abs(view.getXRot() - mc.player.getXRot()) < .1
                        && Math.abs(view.getYRot() - mc.player.getYRot()) < .1 && mc.options.fov().get() == fov, view.getPosition());
                check(id, "composite", live && AwakeningLensProbe.compositing(), live);
            }
            case 98 -> OmniInput.send("primary", "", Phase.TAP);
            case 114 -> OmniInput.send("primary", "", Phase.PRESS);
            case 130 -> OmniInput.send("primary", "", Phase.RELEASE);
            case 145 -> check(id, "contact", StudyView.left("ultimate") > 0 && AwakeningLensProbe.compositing(),
                    StudyView.left("ultimate"));
            case 178 -> {
                check(id, "windup-ticks", windupStart >= 114 && contact - windupStart == (index < 3 ? 6 : 18),
                        contact - windupStart);
                check(id, "freeze-ticks", contact > 0 && thaw - contact == 5, thaw - contact);
                check(id, "finish-ticks", StudyView.casting() && recovered - windupStart == (index < 3 ? 30 : 42),
                        recovered - windupStart);
                OmniInput.send("restore", "", Phase.TAP);
            }
            case 188 -> {
                check(id, "cleanup", !AwakeningLensProbe.compositing() && !StudyView.casting(), StudyView.casting());
                AwakeningReplay.play(id);
            }
            case 288 -> check(id, "replay", preview && Math.abs(replayEnd - replayStart
                    - AwakeningLensProbe.duration(id, true)) < .25 && !returning && !StudyView.casting(), replayEnd - replayStart);
        }
    }
}

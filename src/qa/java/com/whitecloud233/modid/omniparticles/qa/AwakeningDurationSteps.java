package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;
import static com.whitecloud233.modid.omniparticles.qa.AwakeningSteps.server;

/** Check all six HUD timers, then let Star River run to its deadline with no time skips. */
public final class AwakeningDurationSteps {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("OmniDurationQA");
    private static final List<String> ROUTES = List.of("arms", "law", "craft", "bio", "echo", "motion");
    private static final int START = 30, SPAN = 80;
    static final int TICKS = START + (ROUTES.size() - 1) * SPAN + 2480;
    private static final AtomicInteger checks = new AtomicInteger(), failures = new AtomicInteger();
    private static String intro;
    private static long serial;
    private static long deadline; // Read and written on the server thread only.

    private AwakeningDurationSteps() {}

    private static void check(String path, String test, boolean pass, long value) {
        checks.incrementAndGet();
        if (!pass) failures.incrementAndGet();
        LOG.info("OMNI_DURATION_CHECK path={} test={} pass={} value={}", path, test, pass, value);
    }

    public static boolean captureAt(int tick) {
        int t = tick - START - (ROUTES.size() - 1) * SPAN;
        return t == 29 || t == 650 || t == 1527 || t == 2390 || t == 2440;
    }

    public static void step(Minecraft mc, int tick) {
        if (tick == 0) {
            intro = Config.device("hide_awakening_intro");
            Config.device("hide_awakening_intro", "true");
            server(mc, AwakeningSteps::prepare);
        }
        if (tick < START) return;
        int index = Math.min((tick - START) / SPAN, ROUTES.size() - 1);
        int t = tick - START - index * SPAN;
        String id = ROUTES.get(index);
        boolean natural = index == ROUTES.size() - 1;
        switch (t) {
            case 0 -> server(mc, p -> AwakeningSteps.fixture(p, id));
            case 8 -> OmniInput.send("select_base_form", "human", Phase.TAP);
            case 17 -> OmniInput.send("awaken", "", Phase.TAP);
            case 26 -> {
                long next = StudyView.data().getLong("serial");
                int left = StudyView.left("remaining");
                check(id, "hud-start", next > serial && id.equals(StudyView.data().getString("cast"))
                        && (left + 19) / 20 == 120, left);
                serial = next;
                server(mc, p -> {
                    int remaining = AwakeningSteps.state(p).getInt("remaining");
                    deadline = p.level().getGameTime() + remaining;
                    check(id, "server-start", remaining > 2380 && remaining <= 2400, remaining);
                });
            }
            case 45 -> { if (!natural) OmniInput.send("restore", "", Phase.TAP); }
            case 68 -> {
                if (!natural) check(id, "early-exit", !StudyView.casting() && StudyView.left("cooldown") > 0,
                        StudyView.left("cooldown"));
            }
            case 650, 1250, 1850, 2390 -> {
                int left = StudyView.left("remaining");
                check(id, "hud-" + t, StudyView.data().getLong("serial") == serial && left > 0
                        && StudyView.left("cooldown") == 0, left);
                server(mc, p -> {
                    long remaining = AwakeningSteps.state(p).getInt("remaining");
                    check(id, "deadline-" + t, remaining > 0 && p.level().getGameTime() + remaining == deadline, remaining);
                });
            }
            case 1517 -> OmniInput.send("awake_basic", Long.toString(serial), Phase.TAP);
            case 1523 -> server(mc, p -> {
                var state = AwakeningSteps.state(p);
                check(id, "basic-75s", "basic".equals(state.getString("result")) && state.getInt("hits") > 0,
                        state.getInt("hits"));
            });
            case 2440 -> {
                int left = StudyView.left("cooldown");
                check(id, "auto-exit", !StudyView.casting() && left > 0 && left <= 1200, left);
                server(mc, p -> {
                    long delay = PlayerRecords.read(p).getLong("omniparticles:study_demo_awake") - deadline;
                    check(id, "expiry-to-cooldown", !Awakening.active(p) && delay == 1200, delay);
                });
                OmniInput.send("awaken", "", Phase.TAP);
            }
            case 2460 -> {
                check(id, "retry-blocked", !StudyView.casting() && StudyView.left("cooldown") > 0,
                        StudyView.left("cooldown"));
                Config.device("hide_awakening_intro", intro);
                server(mc, p -> LOG.info("OMNI_DURATION_SUMMARY routes={} checks={} failures={}",
                        ROUTES.size(), checks, failures));
            }
        }
    }
}

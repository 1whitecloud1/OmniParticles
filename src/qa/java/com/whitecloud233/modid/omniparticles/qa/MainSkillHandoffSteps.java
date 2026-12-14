package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Checks only client intents and server-replicated state; no direct focus or combat writes. */
public final class MainSkillHandoffSteps {
    private static final Logger LOG = LoggerFactory.getLogger("OmniNativeQA");
    private static final String MAIN = "deconstruct";
    private static int checks, failed;

    private MainSkillHandoffSteps() {}

    public static void step(Minecraft mc, int tick) {
        switch (tick) {
            case 0 -> { checks = failed = 0; tap("restore", ""); }
            case 7 -> tap("combat", MAIN);
            case 16 -> { expect(mc, tick, "human", MAIN, MAIN, "ready"); send("primary", "", Phase.PRESS); }
            case 25 -> { expect(mc, tick, "human", MAIN, MAIN, "beam"); body("cube"); }
            case 34 -> { expect(mc, tick, "cube", "", "", ""); send("primary", "", Phase.RELEASE); }
            case 36, 68, 100 -> body("human");
            case 45 -> { expect(mc, tick, "human", MAIN, MAIN, "ready"); tap("focus_skill", "body"); }
            case 54 -> { expect(mc, tick, "human", MAIN, "", ""); body("puddle"); }
            case 64 -> expect(mc, tick, "puddle", "", "", "");
            case 78 -> { expect(mc, tick, "human", MAIN, "", ""); tap("special", "halo"); }
            case 88 -> { expect(mc, tick, "human", MAIN, "halo", null); body("cube"); }
            case 98 -> expect(mc, tick, "cube", "", "halo", null);
            case 110 -> { expect(mc, tick, "human", MAIN, "halo", null); tap("focus_skill", MAIN); }
            case 120 -> { expect(mc, tick, "human", MAIN, MAIN, "ready"); tap("restore", ""); }
            case 130 -> {
                expect(mc, tick, "native", "", "", "");
                LOG.info("OMNI_HANDOFF_RESULT checks={} failed={} pass={}", checks, failed, checks == 12 && failed == 0);
            }
            default -> {}
        }
    }

    private static void expect(Minecraft mc, int tick, String form, String main, String focus, String phase) {
        var hud = HudStatus.client();
        String actual = ClientMorphs.current(mc.player).form();
        boolean ok = form.equals(actual) && main.equals(hud.main()) && focus.equals(hud.focus())
                && (phase == null || phase.equals(hud.buttons().phase()));
        checks++;
        if (!ok) failed++;
        LOG.info("OMNI_HANDOFF_CHECK tick={} form={} main={} focus={} phase={} pass={}",
                tick, actual, hud.main(), hud.focus(), hud.buttons().phase(), ok);
    }

    private static void body(String id) { tap("select_base_form", id); }
    private static void tap(String key, String arg) { send(key, arg, Phase.TAP); }
    private static void send(String key, String arg, Phase phase) {
        if (!OmniInput.send(key, arg, phase)) throw new IllegalStateException("Rejected input: " + key);
    }
}

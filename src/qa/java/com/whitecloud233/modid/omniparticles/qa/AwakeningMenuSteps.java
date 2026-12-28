package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningReplay;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.study.client.StudyScreen;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import com.whitecloud233.modid.omniparticles.tuning.client.TuningScreen;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import static com.whitecloud233.modid.omniparticles.qa.AwakeningSteps.check;
import static com.whitecloud233.modid.omniparticles.qa.AwakeningSteps.server;

/** Continuation of the six-route trial, exercising the UI, shared cooldown and confirmation path. */
final class AwakeningMenuSteps {
    private static String intro, detail;
    private AwakeningMenuSteps() {}

    static boolean captureAt(int tick) {
        return tick == 57 || tick == 73 || tick == 108 || tick == 128 || tick == 160 || tick == 187;
    }

    static void step(Minecraft mc, int tick) {
        switch (tick) {
            case 5 -> OmniInput.send("select_base_form", "human", Phase.TAP);
            case 12 -> OmniInput.send("awaken", "", Phase.TAP);
            case 20 -> {
                check(!StudyView.casting() && StudyView.left("cooldown") > 0 && "arms".equals(StudyView.main()),
                        "menu", "shared-cooldown", StudyView.left("cooldown"));
                server(mc, p -> PlayerRecords.edit(p).remove("omniparticles:study_demo_awake"));
            }
            case 26, 42 -> StudyView.send("awake");
            case 32 -> {
                check(StudyView.preview() && !StudyView.casting(), "menu", "preview", StudyView.preview());
                OmniInput.send("secondary", "", Phase.TAP);
            }
            case 38 -> check(!StudyView.preview() && !StudyView.casting(), "menu", "cancel", StudyView.preview());
            case 47 -> {
                intro = Config.device("hide_awakening_intro");
                detail = Config.device("awake_detail");
                Config.device("hide_awakening_intro", "true");
                Config.device("awake_detail", "low");
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
            case 49 -> OmniInput.send("primary", "", Phase.PRESS);
            case 50 -> OmniInput.send("primary", "", Phase.RELEASE);
            case 58 -> check(StudyView.casting() && !StudyView.preview() && StudyView.left("skill") == 0,
                    "menu", "confirm-without-attack", StudyView.data().getString("cast"));
            case 63 -> OmniInput.send("primary", "", Phase.TAP);
            case 68 -> check(StudyView.left("skill") > 0, "menu", "low-detail-skill", StudyView.left("skill"));
            case 84 -> OmniInput.send("restore", "", Phase.TAP);
            case 98 -> mc.setScreen(new StudyScreen(new MorphWheel(), false));
            case 114 -> AwakeningReplay.play("arms");
            case 142 -> {
                Config.device("hide_awakening_intro", intro);
                Config.device("awake_detail", detail);
                mc.setScreen(new TuningScreen(new MorphWheel()));
            }
            case 172 -> mc.setScreen(new TuningScreen(new MorphWheel(), true));
            case 197 -> mc.setScreen(null);
        }
    }
}

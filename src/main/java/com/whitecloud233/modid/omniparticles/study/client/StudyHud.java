package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.client.ui.TransferControls;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyMessages;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;

/** Numbers count down from an owner snapshot; labels reflect the local key bindings. */
public final class StudyHud {
    private StudyHud() {}

    public static String[] actions() {
        if (StudyView.casting()) {
            String id=StudyView.data().getString("cast");
            return new String[]{StudyMessages.PREFIX+"skill."+id,StudyMessages.PREFIX+"secondary."+id,"burst","skill"};
        }
        return new String[]{StudyMessages.PREFIX+"confirm",StudyMessages.PREFIX+"cancel","use","recall"};
    }
    private static String key(String id) { return OmniInput.keyLabel(id).getString(); }
    public static String caption(int button, String fallback) {
        if (StudyView.controls() || button!=1 || !HudStatus.client().focus().equals("wings")) return fallback;
        String phase=HudStatus.client().buttons().phase();
        if (phase.equals("rain_ready") || phase.equals("rain_aim")) return tr(phase);
        if (phase.startsWith("rain_wait_")) return tr("rain_wait",phase.substring(10));
        return fallback;
    }
    public static void render(BedrockUiScene scene) {
        var view = StudyView.data();
        boolean casting = StudyView.casting();
        String path = view.getString("cast");
        boolean ready = !casting && !StudyView.preview() && StudyView.rank(StudyView.main())==5
                && !TransferControls.aiming() && !TransferControls.travelling();
        scene.visible("panel/awaken",ready);
        boolean touch=LayoutPrefs.touch();
        String primary=touch?"A":key("primary"), secondary=touch?"B":key("secondary");
        int cooldown = StudyView.left("cooldown");
        if (ready) scene.text("panel/awaken/caption",cooldown>0 ? tr("seconds",(cooldown+19)/20) :
                (touch?"":key("awaken")+"·")+tr("awaken"));
        String text="";
        if (casting) {
            text=AwakeningHud.describe(path,primary,secondary);
        } else if (StudyView.preview()) text=tr("hud.confirm",primary,secondary,seconds("deadline"));
        else if (view.getLong("prime")>StudyView.now()) text=tr("hud.prime",seconds("prime"));
        else if (view.getInt("sample")>0) text=tr("hud.sample",view.getInt("sample"),tr("follow."+StudyView.main()),seconds("sampleUntil"));
        else if (view.contains("target")) {
            var target = view.getCompound("target");
            text=target.getBoolean("pile")?tr("hud.pile"):tr("hud.target",target.getInt("layers"),primary,secondary);
        }
        scene.visible("panel/study",!text.isEmpty());
        if (!text.isEmpty()) {
            scene.size("panel/study",casting?300:240,casting?34:18);
            scene.textScale("panel/study",casting?.76:.64);
            scene.text("panel/study",text);
        }
        var tracked = StudyPath.find(StudyView.tracked());
        boolean welcome = StudyView.welcome();
        boolean shown = !casting && (tracked!=null || welcome);
        scene.visible("panel/track",shown);
        if (!shown) return;
        scene.visible("panel/track/skip",welcome);
        scene.text("panel/track/skip/caption",tr("skip"));
        String goal;
        if (welcome) {
            goal=tr("welcome",OmniInput.wheel().getTranslatedKeyMessage().getString());
        } else {
            int rank=StudyView.rank(tracked.id());
            String step=StudyGuidance.current(tracked);
            long left=seconds(tracked.id()+"Until");
            goal=tr("hud.track",tr("path."+tracked.id()),Math.min(5,rank+1),step)+(left>0?" · "+tr("seconds",left):"");
        }
        var font = Minecraft.getInstance().font;
        var lines = font.getSplitter().splitLines(goal,145,net.minecraft.network.chat.Style.EMPTY);
        var body=new StringBuilder();
        for (var line : lines) {
            if (!body.isEmpty()) body.append('\n');
            body.append(line.getString());
        }
        scene.text("panel/track/text",body.toString());
        scene.visible("panel/track/bar",tracked!=null);
        scene.visible("panel/track/bar_track",tracked!=null);
        if (tracked!=null) scene.clip("panel/track/bar",1-StudyView.rank(tracked.id())/5.0);
    }
    private static long seconds(String key) { return Math.max(0,StudyView.data().getLong(key)-StudyView.now()+19)/20; }
}

package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.study.StudyMessages;
import java.util.Set;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public final class WheelResearch {
    private static final Set<String> CHECKED = Set.of("select_base_form","combat","special","set_body_size","transfer_aim");
    private WheelResearch() {}
    static String tr(String id, Object... args) { return I18n.get(StudyMessages.PREFIX+id,args); }
    static String equipped() {
        String path = StudyView.main();
        return StudyView.rank(path)==5 ? tr("ultimate."+path) : tr("unequipped");
    }
    public static void refresh(BedrockUiScene scene, boolean editing) {
        scene.visible("wheel/research",!editing);
        scene.visible("wheel/research/beacon",StudyView.welcome());
        scene.text("wheel/research/caption",tr("title"));
        scene.visible("wheel/outfit",!editing && StudyView.active());
        scene.text("wheel/outfit/title",tr("equip"));
        scene.text("wheel/outfit/caption",equipped());
        for (String key : new String[]{"values","cooldowns"}) {
            scene.visible("wheel/"+key,!editing);
            scene.text("wheel/"+key+"/caption",tr(key));
        }
    }
    public static void feedback(BedrockUiScene scene) {
        String text = StudyView.feedback();
        scene.visible("feedback",!text.isEmpty());
        scene.text("feedback/message",text);
    }
    public static String price(String intent, String arg, String label) {
        if (!intent.equals("select_base_form")) return label;
        int fee=StudyView.data().getCompound("prices").getInt(arg);
        return fee>0 ? label+" −"+fee : fee<0 ? label+" ×" : label;
    }
    private static String requirement(String intent, String arg) {
        if (!CHECKED.contains(intent)) return "";
        return switch (intent) {
            case "set_body_size" -> switch (arg) { case "0.35" -> "small"; case "2.0" -> "big"; default -> ""; };
            case "transfer_aim" -> "transfer";
            case "special" -> arg.startsWith("detach:") || arg.equals("body") || arg.equals("clear_organs") ? "" : arg;
            case "combat" -> arg.equals("off") ? "" : arg;
            default -> arg;
        };
    }
    public static boolean locked(String intent, String arg, boolean explain) {
        String key = requirement(intent,arg);
        if (key.isEmpty() || StudyView.unlocked(key)) return false;
        if (explain) StudyView.feedback(Component.translatable("growth.omniparticles.require."+key));
        return true;
    }
}

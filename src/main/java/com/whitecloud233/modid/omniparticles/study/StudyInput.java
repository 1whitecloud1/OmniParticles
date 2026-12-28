package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraft.server.level.ServerPlayer;
import static com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;

/** Release belongs to the action which claimed the down edge, even after a cast has ended. */
final class StudyInput {
    private StudyInput() {}
    static void install() {
        OmniIntents.register("study", (p,arg,edge) -> {
            if (edge==Phase.TAP) StudyCommands.request(p,arg);
        });
        OmniIntents.register("awaken", (p,arg,edge) -> {
            if ((edge==Phase.TAP || edge==Phase.PRESS) && arg.isEmpty() && !Awakening.active(p)) StudyCommands.request(p,"awaken");
        });
        OmniIntents.registerAction("primary", (p,arg,edge) -> handle(p,true,arg,edge));
        OmniIntents.registerAction("secondary", (p,arg,edge) -> handle(p,false,arg,edge));
        OmniIntents.register("awake_basic", (p,arg,edge) -> {
            if (Awakening.active(p) && arg.equals(Long.toString(StudyOffers.serial(p)))) {
                Awakening.basic(p,edge);
            }
        });
        OmniIntents.registerAction("transfer_aim", (p,arg,edge) -> {
            if (Awakening.active(p)) return true;
            if (!StudyOffers.offered(p)) return false;
            StudyCommands.request(p,"cancel");
            return true;
        });
        for (String key : new String[]{"special","focus_skill","combat","loadout","mimic_scan","equip_element",
                "hud_previous","set_body_size","cycle_size","mimic_journal_select","mimic_pin","toggle_boat",
                "element_burst","swell_purge","posture"}) {
            OmniIntents.registerAction(key, (p,arg,edge) -> {
                if (Awakening.active(p)) return true;
                StudyOffers.cancel(p);
                return false;
            });
        }
    }
    private static boolean handle(ServerPlayer p, boolean primary, String arg, Phase edge) {
        if (!arg.isEmpty() || Awakening.active(p)) {
            // A stale H/J must not be received by another cast or by the newly restored loadout.
            if (Awakening.active(p) && arg.equals(Long.toString(StudyOffers.serial(p)))) {
                Awakening.input(p,primary,edge);
                StudyWire.refresh(p);
            }
            return true;
        }
        if (!StudyOffers.offered(p)) return false;
        if (!primary || edge==Phase.CANCEL) StudyCommands.request(p,"cancel");
        else if (edge==Phase.TAP || edge==Phase.RELEASE) StudyCommands.request(p,"yes");
        return true;
    }
}

package com.whitecloud233.modid.omniparticles.study;

import com.whitecloud233.modid.omniparticles.awakening.Awakening;
import com.whitecloud233.modid.omniparticles.growth.Growth;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The wheel and !vm use one vocabulary and the same server-side permissions. */
final class StudyCommands {
    private static final Map<ServerPlayer,String> TRACKING = new WeakHashMap<>();
    private StudyCommands() {}

    static String tracking(ServerPlayer p) { return TRACKING.getOrDefault(p,""); }
    static void clear(ServerPlayer p) { TRACKING.remove(p); }

    static void request(ServerPlayer p, String argument) {
        if (argument.equals("prices")) { StudyWire.prices(p); return; }
        if (argument.equals("choices")) { StudyWire.choices(p); return; }
        if (argument.isEmpty()) { StudyWire.refresh(p); return; }
        String[] words = argument.split("/",argument.startsWith("slot/")?3:-1);
        if (words.length > 4 || Arrays.stream(words).anyMatch(String::isBlank)) return;
        if (!perform(p,words)) StudyMessages.tell(p,"help");
        StudyWire.refresh(p);
    }
    private static boolean perform(ServerPlayer p, String[] words) {
        String key = words[0];
        int n = words.length;
        String value = n>1 ? words[1] : "";
        if (n==1) {
            switch (key) {
                case "room" -> { StudyOffers.migration(p); return true; }
                case "yes" -> { StudyOffers.confirm(p); return true; }
                case "cancel" -> { StudyOffers.cancel(p); StudyMessages.tell(p,"cancelled"); return true; }
                case "take" -> { return CraftStudies.command(p,words); }
                case "help" -> { StudyMessages.tell(p,"help"); return true; }
            }
        }
        if (!StudyProgress.active(p)) { StudyMessages.tell(p,"legacy"); return true; }
        if (n==1 && key.equals("seen")) {
            StudyProgress.data(p).putBoolean("seen",true);
            return true;
        }
        if (key.equals("status") && n<=2) { status(p,value); return true; }
        if (key.equals("track") && n==2) {
            if (value.equals("off")) TRACKING.remove(p);
            else if (StudyPath.IDS.contains(value)) TRACKING.put(p,value);
            else return false;
            StudyProgress.data(p).putBoolean("seen",true);
            return true;
        }
        if (key.equals("recall") && (n==1 || n==2 && StudyDevices.SPECS.containsKey(value))) {
            StudyOffers.cancel(p);
            if (n==1) StudyOffers.stop(p);
            StudyDevices.recall(p,value);
            return true;
        }
        if (StudySpace.busy(p)) { StudyMessages.tell(p,"busy"); return true; }
        if (Awakening.active(p)) {
            if (key.equals("act") && (n==1 || n==2 && StudyProgress.main(p).equals(value)))
                Awakening.input(p,true,OmniIntents.Phase.TAP);
            else if (n==1 && key.equals("secondary")) Awakening.input(p,false,OmniIntents.Phase.TAP);
            else StudyMessages.tell(p,"busy");
            return true;
        }
        StudyOffers.dismiss(p);
        if (n==2 && (key.equals("main") || key.equals("equip"))) {
            StudyOffers.select(p,value,key.equals("equip")); return true;
        }
        if (n==2 && key.equals("show") && (value.equals("off") || value.equals("on"))) {
            StudyProgress.data(p).putBoolean("show",value.equals("on")); return true;
        }
        if (key.equals("drill") && (n==1 || n==2 && (value.equals("off") || value.equals("on")))) {
            StudyMarkers.drill(p,!value.equals("off")); return true;
        }
        if (n==2 && key.equals("lesson")) {
            if (OmniIntents.holdingAction(p)) StudyMessages.tell(p,"release"); else PracticeTarget.lesson(p,value);
            return true;
        }
        if (key.equals("pin")) return pin(p,words);
        if (!StudyProgress.demo(p) && Growth.command(p,words)) return true;
        if (n==1 && key.equals("stash")) return CraftStudies.command(p,words);
        if (n==2 && key.equals("farm")) return CraftStudies.command(p,words);
        if (!StudySpace.micro(p)) { StudyMessages.tell(p,"body"); return true; }
        if (OmniIntents.holdingAction(p)) { StudyMessages.tell(p,"release"); return true; }
        if (n==1 && (key.equals("awake") || key.equals("prime") || key.equals("awaken"))) {
            StudyOffers.awaken(p,!key.equals("awaken"),key.equals("prime")); return true;
        }
        if (n==2 && key.equals("build")) { StudyOffers.build(p,value); return true; }
        if (n==1 && key.equals("quick")) {
            String pin = StudyProgress.data(p).getString("pin");
            if (pin.equals("sample1") || pin.equals("sample3")) StudySamples.select(p,pin.charAt(6)-'0');
            else if (!pin.isEmpty() && pin.equals(StudyProgress.main(p))) StudyOffers.awaken(p,true,false);
            else StudyMessages.tell(p,"pin.requires");
            return true;
        }
        if (n==2 && key.equals("sample") && List.of("off","0","1","3").contains(value)) {
            StudySamples.select(p,value.equals("off")?0:Integer.parseInt(value)); return true;
        }
        if (n==1 && (key.equals("dot") || key.equals("trail"))) { StudyMarkers.mark(p,key.equals("trail")); return true; }
        if (key.equals("act") && n <= 2) {
            String path = n==1 ? StudyProgress.main(p) : value;
            return switch (path) {
                case "arms" -> perform(p,new String[]{"guard"});
                case "echo" -> perform(p,new String[]{"migrate"});
                case "craft" -> perform(p,new String[]{"sort"});
                case "law" -> perform(p,new String[]{"redirect","paper"});
                case "motion" -> MotionStudies.command(p,new String[]{"act","motion"});
                case "bio" -> BioStudies.command(p,new String[]{"act","bio"});
                default -> false;
            };
        }
        if (n==1 && key.equals("guard")) { ArmsStudies.guard(p); return true; }
        if (n==2 && key.equals("follow")) { ArmsStudies.follow(p,value); return true; }
        if (n==1 && key.equals("mark")) { EchoStudies.mark(p); return true; }
        if (n==2 && key.equals("gesture")) { EchoStudies.gesture(p,value); return true; }
        if (n==1 && key.equals("migrate")) { StudyDevices.migrate(p); return true; }
        return BioStudies.command(p,words) || CraftStudies.command(p,words);
    }

    private static boolean pin(ServerPlayer p, String[] words) {
        String pin;
        if (words.length==3 && words[1].equals("sample") && (words[2].equals("1") || words[2].equals("3"))
                && StudySamples.valid(p,StudyProgress.main(p),Integer.parseInt(words[2]))) pin = "sample"+words[2];
        else if (words.length==2 && words[1].equals("off")) pin = "";
        else if (words.length==2 && StudyProgress.rank(p,words[1])==5) pin = words[1];
        else { StudyMessages.tell(p,"pin.requires"); return true; }
        StudyProgress.data(p).putString("pin",pin);
        return true;
    }
    private static void status(ServerPlayer p, String id) {
        if (id.isEmpty()) id = StudyProgress.main(p);
        var path = StudyPath.find(id);
        if (path == null) {
            var labels = Component.empty();
            for (String key : StudyPath.IDS) labels.append(StudyMessages.text("path."+key)).append(" "+StudyProgress.rank(p,key)+"  ");
            p.displayClientMessage(labels,true);
            return;
        }
        int rank = StudyProgress.rank(p,id);
        int step = StudyFacts.step(p,id);
        var hint = rank == 5 ? StudyMessages.text("awake."+id) : StudyMessages.text("step."+path.course(rank).get(step));
        StudyMessages.tell(p,"status",StudyMessages.text("path."+id),rank,hint);
    }
}

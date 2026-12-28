package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.HudStatus;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;

/** Localized directions for the next server-confirmed step, never an alternate progression rule. */
final class StudyGuidance {
    record Action(String label, String token) {}
    private StudyGuidance() {}

    static int step(StudyPath path, int rank) {
        var data=StudyView.data();
        return rank==StudyView.rank(path.id()) && data.getLong(path.id()+"Until")>StudyView.now()
                ? Math.min(data.getInt(path.id()+"Step"),Math.max(0,path.course(rank).size()-1)) : 0;
    }
    private static String form() {
        var p=Minecraft.getInstance().player;
        return p==null?"native":ClientMorphs.current(p).form();
    }
    private static String key(String binding) { return OmniInput.keyLabel(binding).getString(); }
    static String current(StudyPath path) {
        String id=path.id();
        int rank=StudyView.rank(id);
        if (rank==5) return tr("awake."+id);
        if (rank>=3 && !id.equals(StudyView.main())) return tr("make_main");
        if (path==StudyPath.ARMS && rank==0) {
            if (!StudyView.unlocked("deconstruct")) return tr("first.cube",key("cube"),key("posture"));
            if (!form().equals("human")) return tr("first.human",key("human"));
            if (!HudStatus.client().focus().equals("deconstruct")) return tr("first.beam");
            if (!StudyView.data().contains("target")) return tr("first.target");
            return tr("first.hold",key("primary"));
        }
        if (rank==0 && (path==StudyPath.BIO || path==StudyPath.CRAFT || path==StudyPath.ECHO || path==StudyPath.LAW)) {
            if (path==StudyPath.ECHO && !StudyView.unlocked("swarm")) return I18n.get("growth.omniparticles.require.swarm");
            if (path==StudyPath.ECHO && !StudyView.unlocked("scout")) return I18n.get("growth.omniparticles.require.scout");
            if (path==StudyPath.BIO && form().equals("native")) return tr("first.scan",key("mimic_scan"));
            if (path==StudyPath.CRAFT && !StudyView.data().getBoolean("stored")) return tr("first.exhibit",key("mimic_scan"));
            if (path==StudyPath.LAW && !StudyView.unlocked("ribbon")) return I18n.get("growth.omniparticles.require.ribbon");
        }
        return task(path,rank,step(path,rank));
    }
    private static String task(StudyPath path, int rank, int step) {
        String key = "task."+path.id()+"."+(rank+1)+"."+step;
        return I18n.exists("study.omniparticles."+key) ? tr(key) : tr("step."+path.course(rank).get(step));
    }
    static String description(StudyPath path, int rank) {
        String id=path.id();
        int done=StudyView.rank(id);
        var course=path.course(rank-1);
        StringBuilder body=new StringBuilder();
        if (rank==done+1) body.append(current(path)).append('\n');
        for(int i=0;i<course.size();i++) {
            String line=task(path,rank-1,i);
            if (rank==done+1 && line.equals(current(path))) continue;
            body.append(i+1).append(". ").append(line).append('\n');
        }
        body.append(tr("effect."+id+"."+rank));
        if (rank==5) {
            body.append('\n').append(AwakeningHud.controls(path));
            body.append('\n').append(tr("price",path.mass(),path.surplus()));
        }
        if (rank==3) body.append('\n').append(tr("third"));
        return body.toString();
    }
    static Action go(StudyPath path) {
        String id=path.id();
        int rank=StudyView.rank(id);
        if (rank==5) return id.equals(StudyView.main()) ? action("preview_awake","awake") : action("equip","equip "+id);
        if (rank>=3 && !id.equals(StudyView.main())) return action("make_main","main "+id);
        if (path==StudyPath.ARMS && rank==0) {
            if (!StudyView.unlocked("deconstruct")) return form().equals("cube") ? action("return","@play") : action("to_forms","@forms");
            if (!form().equals("human")) return action("to_forms","@forms");
            if (!HudStatus.client().focus().equals("deconstruct")) return action("to_combat","@combat");
            if (!StudyView.data().contains("target")) return action("cmd.lesson.ordinary","lesson ordinary");
        }
        String step=path.course(rank).get(step(path,rank));
        String command = switch(step) {
            case "stored" -> "stash";
            case "withdrawn" -> "take";
            case "separated" -> StudyView.data().getString("filter").isEmpty()?"filter":"sort";
            case "clean_sort", "remote_sort", "balanced" -> "build screen";
            case "recalled" -> "recall screen";
            case "guard" -> "guard";
            case "break" -> "lesson elite";
            case "peel" -> "lesson ordinary";
            case "slide" -> "redirect water";
            case "received" -> "redirect paper";
            case "organ_turn" -> "redirect organ";
            case "recoil" -> "recoil";
            case "dry_goal" -> "course";
            case "gestured" -> StudyView.data().getInt("marks")<2 ? "mark" : "gesture watch";
            case "point_return" -> "gesture point";
            case "relay_node" -> "build node";
            case "migrated" -> "migrate";
            case "trail_paper" -> StudyView.left("drill")>0?"trail":"drill on";
            default -> "";
        };
        if (!command.isEmpty()) return action("cmd."+command.replace(' ','.'),command);
        return action("return","@play");
    }
    static Action action(String key,String command) { return new Action(tr(key),command); }
    static String icon(String path) {
        return switch (path) {
            case "arms" -> "armament"; case "motion" -> "tether"; case "law" -> "singularity";
            case "craft" -> "block"; case "bio" -> "entity"; case "echo" -> "decoy";
            default -> "book";
        };
    }
}

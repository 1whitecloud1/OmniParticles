package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningReplay;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import static com.whitecloud233.modid.omniparticles.study.client.StudyGuidance.Action;
import static com.whitecloud233.modid.omniparticles.study.client.StudyGuidance.action;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;

/** Right-hand experiment sheet. Only the body scrolls; the heading, timer and actions stay put. */
final class StudyDetail {
    static final String DECK="drawer/deck_research/";
    private final BedrockUiScene scene;
    private final List<Action> buttons=new ArrayList<>();
    private Action go;
    private int line,limit;
    StudyDetail(BedrockUiScene scene) { this.scene=scene; }
    void scroll(int n) { line=Math.min(limit,Math.max(0,line+n)); }
    void reset() { line=0; }
    String control(String key) {
        if (key.equals("drawer/study_go")) return go==null?"":go.token();
        if (!key.startsWith("drawer/study_")) return "";
        int slot=key.charAt(key.length()-1)-'0';
        return slot>=0 && slot<buttons.size() ? buttons.get(slot).token() : "";
    }
    void display(StudyPath path, int tier, StudyRows.Group group, boolean cinema) {
        buttons.clear();go=null;
        var data=StudyView.data();
        String title,step="",body;
        int pips=0;
        long until=0;
        if (StudyView.preview()) {
            String kind=data.getString("offer"), id=data.getString("item");
            title=tr("confirm");
            until=data.getLong("deadline");
            if (kind.equals("main")) body=tr("route_preview",tr("path."+id));
            else {
                boolean device=kind.equals("build");
                title=tr((device?"device.":"awake.")+id);
                body=tr("price",data.getInt("mass"),data.getInt("cost"))+"\n";
                if (device) body+=tr("lease",data.getInt("loan"))+(data.getBoolean("replace")?"\n"+tr("replace"):"");
                else body+=tr("shared",String.format(java.util.Locale.ROOT,"%.1f",data.getInt("delay")/20.0));
                if (kind.equals("prime")) body+="\n"+tr("prime.wait");
            }
            step=tr("preview");
            buttons.add(action("cancel","cancel"));
            go=action("confirm","yes");
        } else if (group==StudyRows.Group.HOME) {
            String id=path.id();int rank=StudyView.rank(id);
            int viewed=tier==0?Math.min(5,rank+1):tier;
            boolean isNext=rank+1==viewed;
            title=tr("stage",tr("path."+id),viewed)+" · "+tr("reward."+id+"."+viewed);
            step=tr(viewed<=rank?"learned_tag":isNext?"next":"preview");
            if (isNext) {
                pips=StudyGuidance.step(path,rank)+1;
                step=tr("step_count",pips,path.course(rank).size());
                until=data.getLong(id+"Until");
            }
            body=StudyGuidance.description(path,viewed);
            if (viewed==5 && rank==5) {
                if (cinema) {
                    buttons.add(action("quality."+LayoutPrefs.text("awake_detail"),"@quality"));
                    buttons.add(action(LayoutPrefs.enabled("hide_awakening_intro")?"intro.off":"intro.on","@intro"));
                    buttons.add(action(LayoutPrefs.enabled("hide_awakening_water")?"water.off":"water.on","@water"));
                    buttons.add(action("back","@cinema"));
                } else {
                    buttons.add(new Action(tr("replay", AwakeningReplay.replaySeconds(path)), "@playback"));
                    buttons.add(action("cinema","@cinema"));
                }
            }
            if (!cinema) {
                boolean tracked=id.equals(StudyView.tracked());
                buttons.add(action(tracked ? "untrack" : "track",tracked?"track off":"track "+id));
                if (rank>0 && !id.equals(StudyView.main())) buttons.add(action("make_main","main "+id));
                if (buttons.size()<4) buttons.add(action("actions","@actions"));
                if (buttons.size()<4) buttons.add(action("deploy","@deploy"));
                go=StudyGuidance.go(path);
            }
        } else {
            title=group.label();
            String groupId=group.name().toLowerCase(java.util.Locale.ROOT);
            body=tr("note."+groupId);
            if (data.getBoolean("stored")) body+="\n"+tr("stored");
            if (!data.getString("filter").isEmpty()) body+="\n"+tr("filter",data.getString("filter"));
            if (group==StudyRows.Group.DEPLOY) for(var tag:data.getList("devices",10)) {
                var d=(net.minecraft.nbt.CompoundTag)tag;
                body+="\n"+tr("device."+d.getString("kind"))+" · "+tr("seconds",Math.max(0,d.getLong("until")-StudyView.now()+19)/20);
                if (d.contains("input")) body+="\n"+tr("outputs",d.getInt("input"),d.getInt("match"),d.getInt("other"),d.getInt("deposited"));
            }
            if (StudyView.left("drill")>0) step=tr("drill.time",(StudyView.left("drill")+19)/20);
            buttons.add(action("home","@home"));
            if (group!=StudyRows.Group.PRACTICE) buttons.add(action("practice","@practice"));
            if (group!=StudyRows.Group.ACTIONS) buttons.add(action("actions","@actions"));
            if (group!=StudyRows.Group.DEPLOY) buttons.add(action("deploy","@deploy"));
            go=action("return","@play");
        }
        scene.text(DECK+"heading",title);
        scene.text(DECK+"step",step);
        for (int i=0;i<5;i++) scene.visible(DECK+"pips/pip"+i,i<pips);
        scene.text(DECK+"time",until>StudyView.now()?tr("seconds",(until-StudyView.now()+19)/20):"");
        drawText(body);
        for (int i=0;i<4;i++) button("study_"+i,i<buttons.size()?buttons.get(i):null);
        button("study_go",go);
    }
    private void button(String key, Action button) {
        String path="drawer/"+key;
        scene.visible(path,button!=null);
        if (button!=null) {
            scene.visible(path+"/unavailable",false);
            scene.text(path+"/caption",button.label());
        }
    }
    private void drawText(String body) {
        var font=Minecraft.getInstance().font;
        double scale=.507*LayoutPrefs.menuScale();
        var lines=font.getSplitter().splitLines(body,(int)(76/scale),Style.EMPTY);
        int count=Math.max(1,(int)(49/(scale*font.lineHeight)));
        limit=Math.max(0,lines.size()-count);
        scroll(0);
        StringBuilder buffer=new StringBuilder();
        for(int i=line; i<Math.min(lines.size(),line+count); i++) {
            if (!buffer.isEmpty()) buffer.append('\n');
            buffer.append(lines.get(i).getString());
        }
        scene.text(DECK+"detail",buffer.toString());
        scene.visible(DECK+"study_up",line>0);
        scene.visible(DECK+"study_down",line<limit);
    }
}

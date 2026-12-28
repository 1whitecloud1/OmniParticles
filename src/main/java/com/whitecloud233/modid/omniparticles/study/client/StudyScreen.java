package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.awakening.client.AwakeningReplay;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.StudyMessages;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import com.whitecloud233.modid.omniparticles.study.client.StudyRows.Group;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import static com.whitecloud233.modid.omniparticles.study.client.StudyDetail.DECK;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;

/** The original drawer, ladder, migration dialog and outfit cards share their authored hit boxes. */
public final class StudyScreen extends Screen {
    private final MorphWheel parent;
    private final BedrockUiScene scene=new BedrockUiScene("morph_menu");
    private final StudyDetail detail=new StudyDetail(scene);
    private StudyPath path;
    private Group group=Group.HOME;
    private List<StudyGuidance.Action> rows=List.of();
    private int tier,page,slot;
    private String down="", lastOffer="";
    private boolean outfit,cinema,entry,seen;

    public StudyScreen(MorphWheel parent, boolean equip) {
        super(StudyMessages.text("title"));
        this.parent=parent;
        this.outfit=equip;
        path=StudyPath.find(StudyView.tracked());
        if (path==null) path=StudyPath.find(StudyView.main());
        if (path==null) path=StudyPath.ARMS;
    }
    @Override protected void init() { StudyView.send(""); changed(); }
    private void changed() {
        detail.reset();
        for (int i=0;i<8;i++) {
            scene.replay("drawer/row"+i);
            scene.replay(StudyCards.LADDER+"card"+i);
        }
    }
    public double[] controlBounds(String id) { return scene.bounds(id); }
    public boolean controlShown(String id) { return scene.shown(id); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void tick() {
        if (StudyView.active() && !seen) { seen=true; if (StudyView.welcome()) StudyView.send("seen"); }
        String offer = StudyView.data().getString("offer");
        if (!lastOffer.equals(offer)) { lastOffer=offer;detail.reset(); }
        if (StudyView.casting()) minecraft.setScreen(null);
    }
    private boolean migration() {
        var data=StudyView.data();
        return !StudyView.active() || entry && (!data.getBoolean("growth") || !data.getString("mode").equals("survival"));
    }
    @Override public void render(GuiGraphics g, int x, int y, float pt) {
        boolean migration=migration();
        scene.visible("wheel",false);
        scene.visible("migration",migration);
        scene.visible("outfit",!migration && outfit);
        scene.visible("drawer",!migration && !outfit);
        if (migration) StudyCards.migration(scene);
        else if (outfit) StudyCards.outfit(scene);
        else drawer();
        WheelResearch.feedback(scene);
        scene.render(g,width,height,x,y);
    }
    private void drawer() {
        var data=StudyView.data();
        scene.visible("drawer/deck_research",true);
        scene.text("drawer/title",tr("title"));
        String main=StudyView.main();
        String current=main.isEmpty()?tr("unequipped"):tr("path."+main);
        int cooldown=StudyView.left("cooldown");
        scene.text(DECK+"header",tr("current",current)+" · "+(cooldown>0 ? tr("cooldown",(cooldown+19)/20) : tr("ready")));
        scene.visible(DECK+"demo",StudyView.demo());
        scene.text(DECK+"demo",tr("demo"));
        scene.text(DECK+"guide",group.label());
        scene.text(DECK+"status",StudyView.tracked().isEmpty()?"":tr("tracking")+" · "+tr("path."+StudyView.tracked()));
        boolean home=group==Group.HOME;
        scene.visible(DECK+"ladder",home);
        if (home) StudyCards.ladder(scene,path,tier);
        rows=slot>0?StudyRows.choices(slot):StudyRows.build(group);
        int pages=Math.max(1,(rows.size()+7)/8);
        page=Math.min(page,pages-1);
        for(int i=0;i<8;i++) {
            int index=page*8+i;
            String row="drawer/row"+i;
            scene.visible(row,index<rows.size());
            if (index>=rows.size()) continue;
            var entry=rows.get(index);
            scene.text(row+"/caption",entry.label());
            scene.size(row+"/caption",64,14);
            scene.choose(row+"/icon",icon(entry.token()));
            scene.visible(row+"/go",true);
        }
        scene.visible("drawer/filter",group!=Group.PRACTICE && slot==0);
        scene.text("drawer/filter/caption",group.label());
        scene.text("drawer/back/caption",tr("back"));
        scene.visible("drawer/prev",pages>1);
        scene.visible("drawer/next",pages>1);
        scene.text("drawer/page",pages>1?(page+1)+" / "+pages:"");
        scene.visible("drawer/migrate",data.getBoolean("host") && (!data.getBoolean("growth") || !data.getString("mode").equals("survival")));
        scene.text("drawer/migrate/caption",tr("migrate_room"));
        detail.display(path,tier,group,cinema);
    }
    private static String icon(String token) {
        return switch(token.split(" ",2)[0]) {
            case "gene","trait","recoil","course","ready" -> "entity";
            case "toss","feed","stash","take","filter","sort","pause","build" -> "block";
            case "gesture","mark","migrate" -> "decoy";
            case "guard","follow","lesson","sample" -> "armament";
            case "redirect","prime" -> "singularity";
            case "slot","reserve","allow_auto","manual_function","scan_only" -> "auto";
            default -> "book";
        };
    }
    private void group(Group next) { group=next;page=tier=slot=0;cinema=outfit=false;changed(); }
    private void show(StudyPath path, int tier) {
        group(Group.HOME);
        this.path=path;
        this.tier=tier;
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button!=0) return false;
        down=scene.hit(x,y);
        scene.pressed(down);
        return !down.isEmpty();
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        if (button!=0 || down.isEmpty()) return false;
        String key=down;down="";scene.pressed("");
        if (key.equals(scene.hit(x,y))) activate(key);
        return true;
    }
    private void activate(String key) {
        if (key.startsWith("migration/")) {
            switch (key.substring(10)) {
                case "review" -> StudyView.send("room");
                case "confirm" -> StudyView.send("yes");
                case "cancel" -> StudyView.send("cancel");
                default -> { if (StudyView.active()) entry=false; else onClose(); }
            }
            return;
        }
        if (key.equals("outfit/back")) { outfit=false; return; }
        if (key.startsWith("outfit/card")) {
            var selected=StudyPath.values()[key.charAt(key.length()-1)-'0'];
            if (StudyView.rank(selected.id())<5) show(selected,0);
            else StudyView.send("equip "+selected.id());
            return;
        }
        if (key.equals(DECK+"study_up")) { detail.scroll(-2); return; }
        if (key.equals(DECK+"study_down")) { detail.scroll(2); return; }
        if (key.equals("drawer/back")) {
            if (StudyView.preview()) StudyView.send("cancel");
            else if (slot>0) group(Group.PREPARE);
            else if (group!=Group.HOME || tier>0) group(Group.HOME);
            else onClose();
            return;
        }
        String command=detail.control(key);
        if (!command.isEmpty()) { execute(command); return; }
        if (StudyView.preview()) return;
        if (key.startsWith(StudyCards.LADDER+"card")) {
            String[] id=key.substring(StudyCards.LADDER.length()).split("/");
            var path=StudyPath.values()[id[0].charAt(4)-'0'];
            show(path,id[1].equals("head")?0:id[1].charAt(4)-'0'+1);
        } else if (key.equals(StudyCards.LADDER+"outfit")) outfit=true;
        else if (key.equals(StudyCards.LADDER+"practice")) group(Group.PRACTICE);
        else if (key.equals("drawer/migrate")) entry=true;
        else if (key.equals("drawer/filter")) {
            int count=StudyView.demo()?3:4;
            group(Group.values()[(group.ordinal()+1)%count]);
        } else if (key.equals("drawer/next") || key.equals("drawer/prev")) {
            page=Math.floorMod(page+(key.endsWith("next")?1:-1),Math.max(1,(rows.size()+7)/8));
            changed();
        } else if (key.startsWith("drawer/row")) {
            int index=page*8+key.charAt(key.length()-1)-'0';
            if (index>=0 && index<rows.size()) execute(rows.get(index).token());
        }
    }
    private void execute(String token) {
        switch(token) {
            case "@play" -> minecraft.setScreen(null);
            case "@home" -> group(Group.HOME);
            case "@practice" -> group(Group.PRACTICE);
            case "@actions" -> group(Group.ACTIONS);
            case "@deploy" -> group(Group.DEPLOY);
            case "@forms","@combat" -> {minecraft.setScreen(parent);parent.openCategory(token.substring(1));}
            case "@playback" -> AwakeningReplay.play(path.id());
            case "@cinema" -> cinema=!cinema;
            case "@quality" -> LayoutPrefs.cycle("awake_detail",1);
            case "@intro" -> LayoutPrefs.cycle("hide_awakening_intro",1);
            case "@water" -> LayoutPrefs.cycle("hide_awakening_water",1);
            case "@slot1","@slot2","@slot3" -> {slot=token.charAt(5)-'0'; page=0;StudyView.send("choices");changed();}
            default -> {
                StudyView.send(token);
                if (token.startsWith("slot ")) group(Group.PREPARE);
            }
        }
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        if (!outfit && !migration()) detail.scroll(delta>0?-2:2);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (OmniInput.wheelKey(key,scan)) { minecraft.setScreen(null);return true; }
        return super.keyPressed(key,scan,mods);
    }
}

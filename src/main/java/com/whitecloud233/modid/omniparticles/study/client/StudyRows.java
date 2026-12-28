package com.whitecloud233.modid.omniparticles.study.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;
import static com.whitecloud233.modid.omniparticles.study.client.StudyGuidance.Action;

/** Menu entries carry the same verbs accepted by the chat shortcut. */
final class StudyRows {
    enum Group { HOME, DEPLOY, ACTIONS, PREPARE, PRACTICE;
        String label() { return tr("group."+name().toLowerCase(java.util.Locale.ROOT)); }
    }
    private final ArrayList<Action> entries = new ArrayList<>();
    static List<Action> build(Group group) {
        var rows=new StudyRows();
        switch(group) {
            case HOME -> {}
            case DEPLOY -> rows.deploy();
            case ACTIONS -> rows.actions();
            case PRACTICE -> rows.practice();
            case PREPARE -> rows.prepare();
        }
        return rows.entries;
    }
    private void add(String... commands) {
        for(String cmd : commands) entries.add(StudyGuidance.action("cmd."+cmd.replace(' ','.'),cmd));
    }
    private void toggle(String cmd,boolean on) { add(cmd+(on?" off":" on")); }
    private void practice() {
        boolean drill=StudyView.left("drill")>0;
        toggle("drill",drill);
        add("lesson ordinary","lesson elite","lesson shard","lesson stop");
        if (drill) add("dot","trail");
        int rank=StudyView.rank(StudyView.main());
        if(rank>=3) add("sample 1");
        if(rank>=4) add("sample 3");
        if(StudyView.data().getInt("sample")>0) add("sample off");
    }
    private void deploy() {
        String path=StudyView.main();
        int rank=StudyView.rank(path);
        if(rank>=3) add("pin sample 1");
        if(rank>=4) add("pin sample 3");
        if(rank==5) {
            entries.add(StudyGuidance.action("pin.awake","pin "+path));
            add("awake");
            toggle("show",StudyView.data().getBoolean("show"));
        }
        if (!StudyView.data().getString("pin").isEmpty()) add("quick","pin off");
        if(StudyView.has("craft",2)) add("build screen");
        if(StudyView.has("craft",4)) add("build workshop");
        if(StudyView.has("echo",4)) add("build node");
        if(StudyView.has("echo",5)) add("build body");
        add("recall");
        if (rank>0) add("act");
    }
    private void actions() {
        if (!StudyView.demo()) add("handin paper","handin ribbon","handin cobble","exhibit","stash","take");
        add("feed","toss");
        if (StudyView.has("arms",2)) add("guard");
        if (StudyView.has("arms",4)) add("follow wings","follow halo","follow claw","follow off");
        if (StudyView.has("motion",2)) add("act motion");
        if (StudyView.has("law",1)) add("redirect paper");
        if (StudyView.has("law",2)) add("redirect water");
        if (StudyView.has("law",3)) add("redirect delay");
        if (StudyView.has("law",4)) add("redirect organ");
        if (StudyView.has("law",5)) add("prime");
        if (StudyView.has("craft",1)) add("filter","sort","pause");
        if (StudyView.has("bio",2)) {
            var traits=List.of("glide","swim","leap").stream().filter(StudyView.data()::getBoolean).toList();
            for (var id:traits) add("gene "+id,"trait "+id);
            if (traits.contains("glide")) add("ready glide");
            add("recoil");
            if (StudyView.has("bio",4)) {
                for (int i=0;i<traits.size();i++) for(int j=i+1;j<traits.size();j++) add("gene "+traits.get(i)+" "+traits.get(j));
                add("course","course off");
            }
        }
        if (StudyView.has("echo",2)) add("mark","gesture watch","gesture aim","gesture point","gesture screen");
        if (StudyView.has("echo",4)) add("migrate");
        toggle("farm",StudyView.data().getBoolean("farm"));
    }
    private void prepare() {
        var info=StudyView.data().getCompound("growthInfo");
        if (info.isEmpty()) return;
        var slots=info.getString("slots").split(",",-1);
        for (int i=0;i<3;i++) {
            String id = i<slots.length ? slots[i] : "";
            entries.add(new Action(tr("slot",i+1,target(id)),"@slot"+(i+1)));
        }
        var reserves=List.of(0,10,25,40,50,75);
        int current=info.getInt("reserve"), next=reserves.get((reserves.indexOf(current)+1)%reserves.size());
        entries.add(new Action(tr("reserve",current),"reserve "+next));
        for(String key:List.of("allow_auto","scan_only","manual_function")) toggle(key,info.getBoolean(key));
        add("goal");
    }
    static String target(String id) {
        if (id.isEmpty()) return tr("empty");
        if (!id.contains("|")) return I18n.get("form.omniparticles."+id);
        var parts=id.split("\\|");
        if (parts.length<2) return id;
        var key=ResourceLocation.tryParse(parts[1]);
        if (key==null) return parts[1];
        if (parts[0].equals("block")) return BuiltInRegistries.BLOCK.getOptional(key).map(b -> b.getName().getString()).orElse(parts[1]);
        String name=BuiltInRegistries.ENTITY_TYPE.getOptional(key).map(t -> t.getDescription().getString()).orElse(parts[1]);
        return parts.length>2 && !parts[2].equals("0") ? name+" · "+parts[2] : name;
    }
    static List<Action> choices(int slot) {
        var rows = new ArrayList<Action>();
        rows.add(StudyGuidance.action("empty","slot "+slot+" off"));
        for (String id : List.of("cube","ball","paper","ribbon","puddle","swarm","sand","shell")) {
            if (StudyView.unlocked(id)) rows.add(new Action(target(id),"slot "+slot+" "+id));
        }
        var choices=StudyView.data().getString("choices");
        if (!choices.isEmpty()) for (String id : choices.split(",")) {
            if (id.contains("|") && id.length()<=57) rows.add(new Action(target(id),"slot "+slot+" "+id));
        }
        return rows;
    }
}

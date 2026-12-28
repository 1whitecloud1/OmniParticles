package com.whitecloud233.modid.omniparticles.study.client;

import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.util.List;
import static com.whitecloud233.modid.omniparticles.study.client.StudyDetail.DECK;
import static com.whitecloud233.modid.omniparticles.study.client.WheelResearch.tr;

/** The card display only reads confirmed ranks, including the currently equipped ultimate. */
final class StudyCards {
    static final String LADDER=DECK+"ladder/";
    private static final List<String> NUMERALS=List.of("Ⅰ","Ⅱ","Ⅲ","Ⅳ","Ⅴ");
    private StudyCards() {}
    static void ladder(BedrockUiScene scene, StudyPath path, int tier) {
        for (int i=0;i<StudyPath.IDS.size();i++) {
            String id=StudyPath.IDS.get(i), card=LADDER+"card"+i+"/";
            int rank=StudyView.rank(id);
            boolean viewed=path.id().equals(id);
            scene.visible(card+"picked",viewed);
            scene.text(card+"head/caption",tr("stage",tr("path."+id),rank));
            scene.text(card+"head/tags",(id.equals(StudyView.main()) ? tr("main")+" " : "")
                    +(id.equals(StudyView.tracked()) ? tr("tracking") : ""));
            for(int n=0;n<5;n++) {
                String node=card+"node"+n+"/";
                scene.visible(node+"done",n<rank);
                scene.visible(node+"next",n==rank);
                scene.visible(node+"future",n>rank);
                scene.visible(node+"ring",viewed && (tier==0 ? n==Math.min(rank,4) : n==tier-1));
                scene.text(node+"caption",NUMERALS.get(n));
                if (n<rank) scene.color(node+"caption",.1f,.07f,.03f);
                else if (n==rank) scene.color(node+"caption",1,.91f,.56f);
                else scene.color(node+"caption",.75f,.82f,.98f);
            }
        }
        scene.text(LADDER+"outfit/caption",tr("equip"));
        scene.text(LADDER+"practice/caption",tr("practice"));
    }
    static void outfit(BedrockUiScene scene) {
        int learned=0;
        for(int i=0;i<StudyPath.IDS.size();i++) {
            String id=StudyPath.IDS.get(i), card="outfit/card"+i+"/";
            int rank=StudyView.rank(id);
            boolean chosen=rank==5 && id.equals(StudyView.main());
            if (rank==5) learned++;
            scene.visible(card+"selected",chosen);
            scene.visible(card+"locked",rank<5);
            scene.text(card+"route",tr("path."+id));
            scene.text(card+"tag",rank<5?tr("rank",rank):tr(chosen?"equipped":"available"));
            scene.text(card+"ultimate",tr("ultimate."+id));
            scene.text(card+"skill",tr("awake."+id));
        }
        scene.text("outfit/title",tr("equip"));
        scene.text("outfit/count",tr("unlocked",learned));
        scene.text("outfit/current",tr("current",WheelResearch.equipped()));
        scene.text("outfit/status",tr("outfit_help"));
        scene.text("outfit/tip",tr("outfit_tip"));
        scene.text("outfit/back/caption",tr("back"));
    }
    static void migration(BedrockUiScene scene) {
        var data=StudyView.data();
        boolean confirm=StudyView.preview() && data.getString("offer").equals("migrate");
        boolean host=data.getBoolean("host");
        scene.text("migration/title",tr(confirm?"migration_confirm":"title"));
        scene.text("migration/current",tr("current",net.minecraft.client.resources.language.I18n.get("drawer.omniparticles.room_mode."+data.getString("mode"))));
        for (int i=0;i<3;i++) scene.text("migration/line"+i,tr((!host?"migration.guest.":confirm?"migration.confirm.":"migration.keep.")+i));
        for (String id:List.of("keep","review","cancel","confirm","back")) {
            scene.visible("migration/"+id,!host?id.equals("back"):confirm?id.equals("cancel")||id.equals("confirm"):id.equals("keep")||id.equals("review"));
            scene.text("migration/"+id+"/caption",tr(id));
        }
    }
}

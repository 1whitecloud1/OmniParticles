package com.whitecloud233.modid.omniparticles.mimic.client;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.mimic.MimicJournal;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import java.util.List;

/** All actions address one current response. Ignore late replies after a tab or variant click. */
public final class JournalView {
    public interface Receiver{void page(MimicJournal.Page page);}
    public boolean blocks,follow;
    public int filter,wanted,selected=-1,variant;
    public MimicJournal.Page page;
    private static long generation;
    private String query;
    public JournalView(boolean blocks,int filter){this.blocks=blocks;this.filter=filter;}
    public void request(){query=(blocks?"b":"e")+"."+filter+"."+wanted+"."+(selected<0?8:selected)+"."+variant+"."+Long.toUnsignedString(++generation,36);
        OmniInput.send("mimic_journal",query,OmniIntents.Phase.TAP);}
    public boolean accept(MimicJournal.Page result){if(!result.query().equals(query))return false;page=result;wanted=result.index();
        if(selected>=page.rows().size())selected=-1;return true;}
    public void list(boolean b,int f,int i){blocks=b;filter=f;wanted=Math.max(0,i);selected=-1;variant=0;follow=false;page=null;request();}
    public void row(int i){if(page==null||i<0||i>=page.rows().size())return;selected=i;variant=0;follow=!blocks;request();}
    public MimicJournal.Row current(){return page!=null&&selected>=0&&selected<page.rows().size()?page.rows().get(selected):null;}
    public void nextLook(){var r=current();if(r==null)return;variant=(r.variant()+1)%r.variants();follow=false;request();}
    public int pages(){return page==null?1:Math.max(1,(page.total()+7)/8);}
    public List<String> filters(){return blocks?MimicJournal.BLOCKS:MimicJournal.ENTITIES;}
    public void choose(String action){var r=current();if(r==null||!page.query().equals(query))return;
        OmniInput.send("mimic_journal_select",action+"/"+r.token(),OmniIntents.Phase.TAP);}
    public String hint(String id,boolean touch){return switch(id){
        case "killer_rabbit"->"登记兔子后手持铁剑选择";case "illusioner"->"登记唤魔者后手持弓选择";case "furnace_minecart"->"登记普通矿车后手持熔炉选择";
        case "evocation_fang"->"近距离见证尖牙";case "thrown_trident"->"投出三叉戟或近距离见证";case "leash_knot"->"在栅栏上系绳";
        case "shield"->"使用盾牌成功抵挡伤害";case "moving_block"->"见证活塞推动方块";case "elder_guardian_ghost"->"承受一次远古威慑";
        case "glow_frame"->"长按扫描荧光展示框";case "frame"->"长按扫描展示框";
        default->touch?"持续瞄准目标并长按拟态键":"持续瞄准目标并长按 "+key("mimic_scan");};}
    public static String key(String id){return OmniInput.keyLabel(id).getString();}
}

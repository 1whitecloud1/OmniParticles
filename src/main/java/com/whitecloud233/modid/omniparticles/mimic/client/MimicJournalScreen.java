package com.whitecloud233.modid.omniparticles.mimic.client;
import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.mimic.MimicJournal;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The independent source /book screen. Selecting a tile only inspects it; choose performs the action. */
public final class MimicJournalScreen extends Screen implements JournalView.Receiver {
    private final JournalView data=new JournalView(false,1);
    private BedrockUiScene scene;
    private String pressed="";
    public double[] controlBounds(String id){return scene.bounds(id);}
    public boolean controlShown(String id){return scene.shown(id);}
    private boolean party;private String lastMode="";
    public MimicJournalScreen(){super(Component.translatable("mimic.omniparticles.journal.title"));}
    @Override protected void init(){scene=new BedrockUiScene("entity_book");RoomView.request();data.request();}
    public static void receive(MimicJournal.Page page) {
        com.whitecloud233.modid.omniparticles.client.ui.MorphWheel.rememberSampleLabels(page);
        var screen = Minecraft.getInstance().screen;
        if (screen instanceof com.whitecloud233.modid.omniparticles.client.ui.MorphWheel wheel) wheel.journal(page);
        else if (screen instanceof JournalView.Receiver receiver) receiver.page(page);
    }
    @Override public void page(MimicJournal.Page result){data.accept(result);}
    public MimicJournal.Page visiblePage(){return data.page;}
    @Override public void tick(){if(RoomView.ready()&&(RoomView.party()!=party||!RoomView.mode().equals(lastMode))){party=RoomView.party();lastMode=RoomView.mode();data.request();}}
    @Override public boolean isPauseScreen(){return false;}
    private void label(String path,String text){scene.text("book/"+path,text);}
    @Override public void render(GuiGraphics g,int x,int y,float pt){
        for(int i=0;i<8;i++){
            var r=data.page!=null&&i<data.page.rows().size()?data.page.rows().get(i):null;
            String path="book/row"+i;
            scene.visible(path,r!=null);
            if (r==null) continue;
            scene.visible(path+"/picked",i==data.selected);
            scene.visible(path+"/lock",r.status()!=MimicJournal.Status.LEARNED);
            scene.visible(path+"/emblem",r.status()==MimicJournal.Status.LEARNED);
            label("row"+i+"/caption",r.title().getString());
        }
        label("category",data.filters().get(data.filter));
        label("mass",I18n.get("mimic.omniparticles.journal.mass",data.page==null?"…":String.valueOf(data.page.mass())));
        label("page",(data.wanted+1)+" / "+data.pages());
        label("discovered",data.page==null?"":I18n.get("mimic.omniparticles.journal.count",data.page.learned(),data.page.total()));
        scene.visible("book/empty",data.page!=null&&data.page.rows().isEmpty());
        scene.visible("book/left",data.pages()>1);
        scene.visible("book/right",data.pages()>1);
        var r=data.current();boolean touch=com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs.touch();
        scene.visible("book/room",RoomView.ready()&&RoomView.host());
        scene.visible("book/book",r==null);
        scene.visible("book/entity",r!=null&&r.status()==MimicJournal.Status.LEARNED);
        scene.visible("book/lock",r!=null&&r.status()!=MimicJournal.Status.LEARNED);
        scene.visible("book/choose",r!=null);
        scene.visible("book/variant",r!=null&&r.variants()>1);
        if (r!=null) label("variant/caption",I18n.get("hud.omniparticles.scene.book.variant.caption")+"  "+(r.variant()+1)+"/"+r.variants());
        if(r==null){
            label("selection",I18n.get("mimic.omniparticles.journal.select"));
            label("description",touch ? I18n.get("mimic.omniparticles.journal.scan.touch")
                    : I18n.get("mimic.omniparticles.journal.scan.key",JournalView.key("mimic_scan")));
        } else {
            String selection=r.title().getString()+" · "+r.look();
            label("selection",data.follow&&r.variants()>1 ? I18n.get("mimic.omniparticles.journal.follow",selection) : selection);
            label("description",r.status()==MimicJournal.Status.LEARNED?r.detail().replace("{A}",touch?"A":JournalView.key("primary")).replace("{B}",touch?"B":JournalView.key("secondary")):data.hint(r.formId(),touch));
        }
        label("choose/caption",I18n.get(r!=null&&r.status()!=MimicJournal.Status.LEARNED
                ?"mimic.omniparticles.journal.unlock":"mimic.omniparticles.journal.transform"));
        for(String key:new String[]{"mode","friendly","terrain"})scene.visible("book/"+key,RoomView.ready()&&RoomView.host());
        label("mode/caption",I18n.get(switch(RoomView.mode()){
            case "party" -> "mimic.omniparticles.journal.mode.party";
            case "survival" -> "mimic.omniparticles.journal.mode.survival";
            default -> "mimic.omniparticles.journal.mode.auto";
        }));
        label("friendly/caption",I18n.get(RoomView.friendly()
                ?"mimic.omniparticles.journal.friendly.on":"mimic.omniparticles.journal.friendly.off"));
        label("terrain/caption",I18n.get(RoomView.terrain()
                ?"mimic.omniparticles.journal.terrain.on":"mimic.omniparticles.journal.terrain.off"));
        scene.render(g,width,height,x,y);
    }
    @Override public boolean mouseClicked(double x,double y,int b){if(b!=0||scene==null)return false;pressed=scene.hit(x,y);scene.pressed(pressed);return !pressed.isEmpty();}
    @Override public boolean mouseReleased(double x,double y,int b){if(b!=0||pressed.isEmpty())return false;String path=pressed;pressed="";scene.pressed("");if(!path.equals(scene.hit(x,y)))return true;
        if(!path.startsWith("book/"))return false;String k=path.substring(5).split("/")[0];
        if(k.matches("row[0-7]"))data.row(k.charAt(3)-'0');
        else switch(k){case "prev","next"->data.list(false,1+Math.floorMod(data.filter-1+(k.equals("prev")?-1:1),10),0);
            case "left","right"->data.list(false,data.filter,Math.min(data.pages()-1,Math.max(0,data.wanted+(k.equals("left")?-1:1))));
            case "variant"->data.nextLook();case "choose"->{if(data.current()!=null){data.choose(data.follow?"aim":"pick");onClose();}}
            case "close"->onClose();case "terrain","friendly","mode"->RoomView.toggle(k.equals("friendly")?"friendly_damage":k);default->{return false;}}
        return true;}
    @Override public boolean keyPressed(int k,int s,int m){if(k==GLFW.GLFW_KEY_PAGE_UP||k==GLFW.GLFW_KEY_PAGE_DOWN){
        data.list(false,data.filter,Math.min(data.pages()-1,Math.max(0,data.wanted+(k==GLFW.GLFW_KEY_PAGE_UP?-1:1))));return true;}return super.keyPressed(k,s,m);}
}

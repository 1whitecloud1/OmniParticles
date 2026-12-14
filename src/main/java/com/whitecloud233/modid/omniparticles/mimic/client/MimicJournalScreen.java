package com.whitecloud233.modid.omniparticles.mimic.client;
import com.whitecloud233.modid.omniparticles.client.ui.BedrockUiScene;
import com.whitecloud233.modid.omniparticles.mimic.MimicJournal;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import net.minecraft.client.Minecraft;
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
    public MimicJournalScreen(){super(Component.literal("实体图鉴"));}
    @Override protected void init(){scene=new BedrockUiScene("entity_book");RoomView.request();data.request();}
    public static void receive(MimicJournal.Page r){if(Minecraft.getInstance().screen instanceof com.whitecloud233.modid.omniparticles.client.ui.MorphWheel w){w.journal(r);return;}if(Minecraft.getInstance().screen instanceof JournalView.Receiver receiver)receiver.page(r);}
    @Override public void page(MimicJournal.Page result){data.accept(result);}
    public MimicJournal.Page visiblePage(){return data.page;}
    @Override public void tick(){if(RoomView.ready()&&(RoomView.party()!=party||!RoomView.mode().equals(lastMode))){party=RoomView.party();lastMode=RoomView.mode();data.request();}}
    @Override public boolean isPauseScreen(){return false;}
    private void label(String path,String text){scene.text("book/"+path,text);}
    @Override public void render(GuiGraphics g,int x,int y,float pt){
        for(int i=0;i<8;i++){var r=data.page!=null&&i<data.page.rows().size()?data.page.rows().get(i):null;
            label("row"+i+"/caption",r==null?"":(r.status()==MimicJournal.Status.LEARNED?"✓ ":"· ")+r.title().getString());}
        label("category",MimicJournal.ENTITIES.get(data.filter)+"  "+(data.wanted+1)+"/"+data.pages()+"  ·  质量 "+(data.page==null?"…":Integer.toString(data.page.mass())));
        var r=data.current();boolean touch=com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs.touch();
        if(r==null){label("selection","选择一个形态");label("description",touch?"短按拟态键采方块，长按采实体":"短按 "+JournalView.key("mimic_scan")+" 采方块，长按 "+JournalView.key("mimic_scan")+" 采实体");}
        else{
            label("selection",r.title().getString()+" · "+r.look()+(data.follow&&r.variants()>1?"（同种随准星）":""));
            label("description",r.status()==MimicJournal.Status.LEARNED?r.detail().replace("{A}",touch?"A":JournalView.key("primary")).replace("{B}",touch?"B":JournalView.key("secondary")):data.hint(r.formId(),touch));
        }
        label("choose/caption",r!=null&&r.status()!=MimicJournal.Status.LEARNED?"尝试解锁":"变身");
        for(String key:new String[]{"mode","friendly","terrain"})scene.visible("book/"+key,RoomView.ready()&&RoomView.host());
        label("mode/caption",switch(RoomView.mode()){case "party"->"拍片";case "survival"->"生存";default->"自动";});
        label("friendly/caption","友伤"+(RoomView.friendly()?"开":"关"));label("terrain/caption","地形"+(RoomView.terrain()?"开":"关"));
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

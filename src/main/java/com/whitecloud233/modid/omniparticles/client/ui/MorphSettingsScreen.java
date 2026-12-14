package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.settings.AutoPreferences;
import com.whitecloud233.modid.omniparticles.settings.LayoutChoices;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** The settings drawer uses the same authored scene and controls as the original wheel, not a config list. */
public final class MorphSettingsScreen extends Screen {
    private static String tr(String key){return Component.translatable(key).getString();}
    private final Screen parent;private final BedrockUiScene scene=new BedrockUiScene("morph_menu");
    private static final List<String> FILTERS=List.of("drawer.omniparticles.settings.1","drawer.omniparticles.settings.2","drawer.omniparticles.settings.3","drawer.omniparticles.settings.4","drawer.omniparticles.settings.5");
    private boolean device;private int filter,page; private String down="";private List<Row> rows=List.of();
    private record Row(String key,String label,String kind,boolean available,String marker){}
    public MorphSettingsScreen(String section,Screen parent){super(Component.translatable("drawer.omniparticles.settings.6"));this.parent=parent;device="touch".equals(section);}
    @Override protected void init(){RoomView.request();replay();}
    private void replay(){
        for(String k:List.of("scan","title","corner_tl","corner_tr","corner_bl","corner_br"))scene.replay("drawer/"+k);
        for(int i=0;i<8;i++){scene.replay("drawer/row"+i);scene.replay("drawer/row"+i+"/glint");}
    }
    private List<Row> collect(){
        var result=new ArrayList<Row>();
        if(device){for(var r:LayoutChoices.ROWS)result.add(new Row(r.id(),tr(r.label())+"  "+LayoutPrefs.caption(r.id()),"layout",true,"cycle"));}
        else {
            String group=filter==0?"":AutoPreferences.ROWS.get(filter-1).id();
            for(var r:AutoPreferences.ROWS)if(r.group().equals(group))
                result.add(new Row(r.id(),tr(r.label())+" · "+(!RoomView.ready()?"…":RoomView.auto(r.id())?tr("drawer.omniparticles.settings.7"):tr("drawer.omniparticles.settings.8")),"auto",RoomView.writable(),!RoomView.ready()?"cycle":RoomView.auto(r.id())?"on":"off"));
            if(RoomView.host()&&(filter==0||group.equals("terrain")))
                result.add(new Row("absorb_breaks_blocks",tr("drawer.omniparticles.absorb")+" · "+(RoomView.absorb()?tr("drawer.omniparticles.settings.7"):tr("drawer.omniparticles.settings.8")),"room",true,RoomView.absorb()?"on":"off"));
            if(RoomView.host()&&(filter==0||group.equals("work")))
                result.add(new Row("swell_decay",tr("drawer.omniparticles.decay")+" · "+RoomView.decayLabel(),"room",true,switch(RoomView.decayOverride()){case 1->"on";case 0->"off";default->"cycle";}));
        }
        return result;
    }
    private void visible(String k,boolean visible){scene.visible("drawer/"+k,visible);}
    private void label(String k,String v){scene.text("drawer/"+k,v);}
    private void update(){
        rows=collect();int pages=Math.max(1,(rows.size()+7)/8);page=Math.min(pages-1,page);
        scene.visible("wheel",false);scene.visible("drawer",true);
        for(String k:List.of("blocks","entities","star","variant","choose","selection","pick_hint","traits","shell","core",
           "mode","terrain","friendly_damage","room_label","shell_ray","core_ray","shell_book","core_book","free","loadout","preview","deck_journal","deck_recipes"))visible(k,false);
        for(String k:List.of("deck_settings","auto","touch","back"))visible(k,true);
        visible("auto/mark",!device);visible("touch/mark",device);visible("prev",pages>1);visible("next",pages>1);visible("filter",!device);visible("all",!device);
        label("title",tr("drawer.omniparticles.settings.6"));label("page",(page+1)+" / "+pages);label("filter/caption",tr(FILTERS.get(filter)));
        label("deck_settings/note",device?tr("drawer.omniparticles.settings.9"):tr("drawer.omniparticles.settings.10"));
        for(int i=0;i<8;i++){String id="row"+i;int j=page*8+i;visible(id,j<rows.size());if(j>=rows.size())continue;
            Row row=rows.get(j);label(id+"/caption",row.label);visible(id+"/picked",false);visible(id+"/unavailable",!row.available);
            scene.choose("drawer/"+id+"/icon",row.kind.equals("layout")?"layout":"auto");
            String marker=row.marker;
            for(String m:List.of("on","off","cycle","go"))visible(id+"/"+m,m.equals(marker));
        }
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){update();scene.render(g,width,height,x,y);}
    public double[] bounds(String control){return scene.bounds("drawer/"+control);}
    @Override public boolean mouseClicked(double x,double y,int b){if(b!=0)return false;
        down=scene.hit(x,y);scene.pressed(down);return !down.isEmpty();}
    @Override public boolean mouseReleased(double x,double y,int b){if(b!=0)return false;
        String path=scene.hit(x,y),was=down;down="";scene.pressed("");if(!was.equals(path)||!path.startsWith("drawer/"))return false;
        String name=path.substring(7);switch(name){
            case "auto","touch"->{device=name.equals("touch");filter=page=0;replay();}
            case "back"->onClose();
            case "all"->{if(!device)RoomView.toggleAuto("all");}
            case "filter"->{if(!device){filter=(filter+1)%FILTERS.size();page=0;replay();}}
            case "prev","next"->{int count=Math.max(1,(rows.size()+7)/8);page=Math.floorMod(page+(name.equals("next")?1:-1),count);replay();}
            default->{if(name.length()==4&&name.startsWith("row")){int i=page*8+name.charAt(3)-'0';
                if(i>=0&&i<rows.size()){var r=rows.get(i);if(r.available){switch(r.kind){case "room"->RoomView.toggle(r.key);case "layout"->LayoutPrefs.cycle(r.key,1);default->RoomView.toggleAuto(r.key);}}}
            }}
        }return true;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}

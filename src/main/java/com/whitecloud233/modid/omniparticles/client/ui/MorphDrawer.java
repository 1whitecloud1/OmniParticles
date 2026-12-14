package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.mimic.MimicJournal;
import com.whitecloud233.modid.omniparticles.mimic.client.JournalView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Same named nodes as touch_menu, touch_surface and MenuStage. Display and input share geometry. */
public final class MorphDrawer extends Screen implements JournalView.Receiver{
    private static String tr(String key){return Component.translatable(key).getString();}
    private static final List<String> CONTROLS=List.of("blocks","entities","filter","star","variant","choose","shell_ray","core_ray","shell_book","core_book","free","auto","touch","all","mode","terrain","friendly_damage","loadout");
    private static final List<String> RECIPES=List.of("steam","pulse","lantern","storm","water","amber");
    private static final List<String> TITLES=List.of("drawer.omniparticles.catalog.1","drawer.omniparticles.catalog.2","drawer.omniparticles.catalog.3","drawer.omniparticles.catalog.4","drawer.omniparticles.catalog.5","drawer.omniparticles.catalog.6");
    private final Screen parent;private String section,picking="",pressed="",oldMode="";private BedrockUiScene scene;
    private final JournalView view;
    public MorphDrawer(String page,Screen parent){super(Component.translatable("wheel.omniparticles.name"));this.section=page;this.parent=parent;view=new JournalView(!page.equals("entities"),0);}
    @Override protected void init(){if(section.equals("settings")||section.equals("auto")){minecraft.setScreen(new MorphSettingsScreen(section,parent));return;}
        scene=new BedrockUiScene("morph_menu");RoomView.request();view.request();resetEntry();}
    @Override public void page(MimicJournal.Page result){view.accept(result);}
    public MimicJournal.Page visiblePage(){return view.page;}
    public double[] controlBounds(String id){return scene.bounds(id);}
    public boolean controlShown(String id){return scene.shown(id);}
    private void show(String p,boolean b){scene.visible("drawer/"+p,b);}private void caption(String p,String s){scene.text("drawer/"+p,s);}
    private boolean journal(){return !section.equals("recipes");}
    private void resetEntry(){for(String n:List.of("scan","title","corner_tl","corner_tr","corner_bl","corner_br"))scene.replay("drawer/"+n);
        for(int i=0;i<8;i++){scene.replay("drawer/row"+i);scene.replay("drawer/row"+i+"/glint");}}
    @Override public void tick(){if(scene!=null&&RoomView.ready()&&!oldMode.equals(RoomView.mode()+RoomView.party())){oldMode=RoomView.mode()+RoomView.party();view.request();}}
    private static String material(String id){if(id.isEmpty())return tr("drawer.omniparticles.catalog.7");var loc=ResourceLocation.tryParse(id);return loc==null?id:BuiltInRegistries.BLOCK.getOptional(loc).map(b->b.getName().getString()).orElse(id);}
    private static String trait(String id,boolean shell){if(id.isEmpty())return shell?tr("drawer.omniparticles.catalog.8"):tr("drawer.omniparticles.catalog.9");String key=com.whitecloud233.modid.omniparticles.elements.Element.materialFamily(id);
        return shell?switch(key){case "powder_snow"->tr("drawer.omniparticles.catalog.10");case "slime_block"->tr("drawer.omniparticles.catalog.11");case "leaves"->tr("drawer.omniparticles.catalog.12");case "obsidian"->tr("drawer.omniparticles.catalog.13");case "sponge"->tr("drawer.omniparticles.catalog.14");case "honey_block"->tr("drawer.omniparticles.catalog.15");default->tr("drawer.omniparticles.catalog.16");}:
            switch(key){case "magma_block"->tr("drawer.omniparticles.catalog.17");case "redstone_block"->tr("drawer.omniparticles.catalog.18");case "glowstone"->tr("drawer.omniparticles.catalog.19");case "lightning_rod"->tr("drawer.omniparticles.catalog.20");case "sea_lantern"->tr("drawer.omniparticles.catalog.21");case "amethyst_block"->tr("drawer.omniparticles.catalog.22");default->tr("drawer.omniparticles.catalog.23");};}
    @Override public void render(GuiGraphics g,int x,int y,float pt){if(scene==null)return;scene.visible("wheel",false);scene.visible("drawer",true);
        boolean journal=journal(),entity=journal&&!view.blocks,admin=entity&&RoomView.host()&&RoomView.ready();var sel=view.current();
        var active=new HashSet<>(journal?Set.of("blocks","entities","filter","star","choose"):Set.of("shell_ray","shell_book","core_ray","core_book","free","loadout"));if(entity)active.add("variant");if(admin)active.addAll(List.of("mode","terrain","friendly_damage"));
        for(String k:CONTROLS)show(k,active.contains(k));for(String tab:List.of("blocks","entities","auto","touch"))show(tab+"/mark",journal&&tab.equals(view.blocks?"blocks":"entities"));
        show("deck_journal",journal);show("deck_recipes",!journal);show("deck_settings",false);show("room_label",admin);show("preview",journal);
        show("selection",journal);show("pick_hint",journal&&sel==null);show("traits",!journal);show("shell",!journal);show("core",!journal);
        caption("title",!picking.isEmpty()?(picking.equals("shell")?tr("drawer.omniparticles.catalog.24"):tr("drawer.omniparticles.catalog.25")):entity?tr("wheel.omniparticles.entity_catalog"):journal?tr("drawer.omniparticles.catalog.26"):tr("wheel.omniparticles.recipes"));
        caption("page",!journal?"1 / 1":(view.wanted+1)+" / "+view.pages());show("prev",journal&&view.pages()>1);show("next",journal&&view.pages()>1);
        caption("filter/caption",view.filters().get(view.filter));caption("star/caption",sel!=null&&sel.favorite()?tr("drawer.omniparticles.catalog.27"):tr("drawer.omniparticles.catalog.28"));
        caption("variant/caption",sel==null?tr("drawer.omniparticles.catalog.29"):sel.look());caption("selection",sel==null?"":sel.title().getString()+(entity?" · "+sel.look():""));
        scene.choose("drawer/preview",sel==null?"":view.blocks?"block":"entity");
        caption("mode/caption",RoomView.modeLabel());caption("terrain/caption",tr("drawer.omniparticles.terrain")+" · "+(RoomView.terrain()?tr("drawer.omniparticles.catalog.30"):tr("drawer.omniparticles.catalog.31")));caption("friendly_damage/caption",tr("drawer.omniparticles.friendly")+" · "+(RoomView.friendly()?tr("drawer.omniparticles.catalog.30"):tr("drawer.omniparticles.catalog.31")));
        String sh=view.page==null?"":view.page.shell(),co=view.page==null?"":view.page.core();
        caption("shell",material(sh));caption("core",material(co));caption("traits",trait(sh,true)+" + "+trait(co,false));
        for(int i=0;i<8;i++){String row="row"+i;var r=journal&&view.page!=null&&i<view.page.rows().size()?view.page.rows().get(i):null;
            boolean present=journal?r!=null:i<RECIPES.size();show(row,present);if(!present)continue;
            caption(row+"/caption",journal?(r.favorite()?"★ ":"")+r.title().getString():tr(TITLES.get(i)));
            show(row+"/unavailable",journal&&r.status()!=MimicJournal.Status.LEARNED);
            show(row+"/picked",journal&&sel!=null&&view.selected==i);
            for(String mark:List.of("on","off","cycle","go"))show(row+"/"+mark,!journal&&mark.equals("go"));
            scene.choose("drawer/"+row+"/icon",journal?(r.status()==MimicJournal.Status.LOCKED&&view.blocks?"lock":view.blocks?"block":"entity"):RECIPES.get(i));}
        scene.render(g,width,height,x,y);}
    @Override public boolean mouseClicked(double x,double y,int b){if(b!=0||scene==null)return false;pressed=scene.hit(x,y);scene.pressed(pressed);return !pressed.isEmpty();}
    @Override public boolean mouseReleased(double x,double y,int b){if(b!=0||pressed.isEmpty())return false;String k=pressed;pressed="";scene.pressed("");
        if(!k.equals(scene.hit(x,y))||!k.startsWith("drawer/"))return true;k=k.substring(7);var sel=view.current();
        if(k.matches("row[0-7]")){int i=k.charAt(3)-'0';
            if(!journal()){if(i<RECIPES.size())selectRecipe(RECIPES.get(i));}
            else if(view.page!=null&&i<view.page.rows().size()){
                var r=view.page.rows().get(i);if(view.blocks&&r.status()!=MimicJournal.Status.LEARNED){
                    if(minecraft.player!=null)minecraft.player.displayClientMessage(Component.translatable("drawer.omniparticles.catalog.32"),true);}
                else if(!picking.isEmpty()&&view.blocks){OmniInput.send("mimic_journal_select",picking+"/"+r.token(),OmniIntents.Phase.TAP);section="recipes";picking="";view.list(true,0,0);resetEntry();}
                else view.row(i);}return true;}
        switch(k){case "blocks","entities"->{if(!picking.isEmpty()&&k.equals("entities"))break;section=k;view.list(k.equals("blocks"),0,0);resetEntry();}
            case "filter"->{view.list(view.blocks,(view.filter+1)%view.filters().size(),0);resetEntry();}
            case "prev","next"->{view.list(view.blocks,view.filter,Math.floorMod(view.wanted+(k.equals("prev")?-1:1),view.pages()));resetEntry();}
            case "variant"->view.nextLook();case "star"->{if(sel!=null){view.choose("star");view.request();}}
            case "choose"->{if(sel!=null){view.choose(view.follow?"aim":"pick");minecraft.setScreen(null);}}
            case "mode","terrain","friendly_damage"->RoomView.toggle(k);
            case "shell_ray","core_ray"->{OmniInput.send("equip_element",k.equals("shell_ray")?"sample_shell":"sample_core",OmniIntents.Phase.TAP);view.request();}
            case "shell_book","core_book"->{picking=k.equals("shell_book")?"shell":"core";section="blocks";view.list(true,0,0);resetEntry();}
            case "free"->selectRecipe("free");case "loadout"->{if(parent instanceof MorphWheel wheel){minecraft.setScreen(wheel);wheel.pinCurrent();}}
            case "back"->{if(!picking.isEmpty()){picking="";section="recipes";view.list(true,0,0);resetEntry();}else onClose();}default->{return false;}}return true;}
    private void selectRecipe(String id){OmniInput.send("equip_element",id,OmniIntents.Phase.TAP);minecraft.setScreen(null);}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}

package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.forms.BodySizePreset;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.settings.client.RoomView;
import com.whitecloud233.modid.omniparticles.study.client.StudyScreen;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import com.whitecloud233.modid.omniparticles.study.client.WheelResearch;
import com.whitecloud233.modid.omniparticles.tuning.client.TuningScreen;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Supplier;

/** Port of touch_menu, WheelBindings and MenuStage. Pixels and hit boxes share the very same
 * moving nodes; a category is not itself a form change. All execution still uses server intents. */
public final class MorphWheel extends Screen {
    private static final List<String> CATS=List.of("forms","scale","combat","mobility","mixture","blocks","entities","auto");
    private static final List<String> CAT_NAMES=List.of("wheel.omniparticles.forms","wheel.omniparticles.scale","wheel.omniparticles.combat","wheel.omniparticles.mobility","wheel.omniparticles.mixture","form.omniparticles.block","wheel.omniparticles.entity_catalog","wheel.omniparticles.automation");
    static final List<String> COATS=List.of("none","steam","storm","pulse","lantern","water","amber","free");
    static final List<String> ORGANS=List.of("wings","halo","claw");
    private static final List<String> TYPES=List.of("steam","pulse","lantern","storm","water","amber");
    private static final Map<String,List<Row>> REG=new LinkedHashMap<>();
    private static final Map<String,String> FORM_ICON=Map.of("puddle","water","ribbon","tether","ball","pulse","paper","camouflage","sand","ferrofluid","shell","armament");
    private static final Map<String,String> ORG_NAME=Map.of("wings","wheel.omniparticles.organ.wings","halo","wheel.omniparticles.organ.halo","claw","wheel.omniparticles.organ.claw");
    record Row(String label,String intent,String arg,String icon,Supplier<? extends Screen> factory){
        String title(){if(intent.equals("become_human"))return formName("human");if(intent.equals("select_base_form"))return formName(arg);if(intent.equals("combat")&&List.of("deconstruct","cannon","singularity").contains(arg))return tr("wheel.omniparticles."+arg);return intent.equals("mimic_pin")?label:tr(label);}
        String id(){return intent+":"+arg;}
    }
    // Keep the server-supplied translation component, not a snapshot in one language.
    // Old saves still use their literal label until the matching journal sample is seen.
    private record Sample(Component title, String icon) {}
    private static final Map<String,Sample> samples = new LinkedHashMap<>(32,.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,Sample> entry) { return size()>32; }
    };
    public static void rememberSampleLabels(com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Page page) {
        String icon = page.blocks() ? "block" : "entity";
        for (var sample : page.rows()) {
            if (!sample.pin().isEmpty()
                    && sample.status()==com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Status.LEARNED) {
                samples.put("mimic_pin:"+sample.pin(),new Sample(sample.title(),icon));
            }
        }
    }
    static void clearSampleLabels(){samples.clear();}
    static final class Pin{
        final String base,coat;
        Pin(String v){String[] a=v.split("~",2);base=a[0];coat=a.length>1?a[1]:"";}
        Pin(String base,String coat){this.base=base;this.coat=coat;}
        String code(){return base+(coat.isEmpty()?"":"~"+coat);}
    }
    private final BedrockUiScene scene=new BedrockUiScene("morph_menu");
    private List<Row> options=List.of();
    private String category="",pressed="",target="";private int page,editing=-1;
    private long change=0,down=0;private double pressX,pressY;
    private Row held;private boolean fired,sectionDown;
    public MorphWheel(){super(Component.translatable("wheel.omniparticles.name"));}
    public static void register(String page,String label,String intent,String arg){
        var row=new Row(label,intent,arg,iconFor(intent,arg),null);insert(page,row);
    }
    public static void registerScreen(String page,String label,Supplier<? extends Screen> factory){insert(page,new Row(label,"screen",label,"book",factory));}
    private static void insert(String p,Row e){var l=REG.computeIfAbsent(p,k->new ArrayList<>());l.removeIf(r->r.label.equals(e.label));l.add(e);}
    private static String iconFor(String cmd,String arg){return switch(cmd){
        case "become_human"->"human";case "restore"->"native";case "select_base_form"->FORM_ICON.getOrDefault(arg,arg);
        case "combat","special","equip_element"->switch(arg){case "off","body"->"human";case "sample_shell","sample_core","clear","free"->"mixture";default->arg.startsWith("detach:")?arg.substring(7):arg;};
        case "set_body_size","cycle_size"->"scale";case "toggle_boat","boat_boarding"->"boat";case "swell_compress"->"compress";case "swell_purge"->"purge";
        case "mimic_scan","mimic_journal_select"->"block";case "special_recall"->"halo";case "element_burst"->"mixture";default->"auto";};}
    private static String tr(String key,Object... args){return Component.translatable(key,args).getString();}
    static String formName(String key){return BaseForm.byId(key)!=null||List.of("native","block","entity","boat").contains(key)?tr("form.omniparticles."+key):key;}
    private static Row row(String label,String cmd,String arg){return new Row(label,cmd,arg,iconFor(cmd,arg),null);}
    private Row pageRow(String label,String page,String icon){return new Row(label,"page",page,icon,()->new MorphDrawer(page,this));}
    private static Row match(String group,String cmd,String arg,String fallback){for(Row r:REG.getOrDefault(group,List.of()))if(cmd.equals(r.intent)&&arg.equals(r.arg))return r;return row(fallback,cmd,arg);}
    private static Row find(String id){
        if(id==null||id.isEmpty())return null;
        if(id.equals("transfer_aim:"))return transferRow();
        if(id.equals("special:scout"))return new Row("wheel.omniparticles.scout","special","scout","scout",null);
        if (id.matches("mimic_pin:[a-f0-9-]{36}")) {
            var seen = samples.get(id);
            String token = id.substring("mimic_pin:".length());
            if (seen!=null) return new Row(seen.title().getString(),"mimic_pin",token,seen.icon(),null);
            for (int i=0;i<3;i++) {
                var data = SavedWheelPins.get(i);
                if (new Pin(data.id()).base.equals(id)) return new Row(data.label(),"mimic_pin",token,data.icon(),null);
            }
            return null;
        }
        if(id.equals("skill:throw"))return new Row("wheel.omniparticles.throw","unsupported","throw","throw",null);
        // Old Java settings contained a translation key, not an action; keep supported slots valid.
        for(var rows:REG.values())for(Row r:rows)if(r.id().equals(id)||r.label.equals(id))return r;
        if(id.equals("form.omniparticles.human")||id.equals("become_human:"))return row("form.omniparticles.human","become_human","");
        for(var preset:BodySizePreset.ASCENDING)if(id.equals("set_body_size:"+preset.id()))return row(sizeLabel(preset.id()),"set_body_size",preset.id());
        return null;
    }
    public static String slotValue(int i){return SavedWheelPins.get(i).id();}
    static Pin pin(int i){return new Pin(slotValue(i));}
    private static void save(int i,Pin p){Row r=find(p.base);SavedWheelPins.set(i,p.code(),r==null?"":r.icon,r==null?"":r.title());}
    public static void replaceSlot(int i,String id){save(i,new Pin(id));}
    private static void assign(int i,Pin p){for(int j=0;j<3;j++)if(i!=j&&slotValue(j).equals(p.code())){var old=SavedWheelPins.get(i);SavedWheelPins.set(j,old.id(),old.icon(),old.label());break;}save(i,p);}
    static String pinIcon(int slot){var r=find(pin(slot).base);return r==null?"":r.icon;}
    public static Component pinLabel(int slot){Pin pin=pin(slot);var r=find(pin.base);if(r==null)return Component.translatable("wheel.omniparticles.short.empty");String name=r.title();
        if(COATS.indexOf(pin.coat)>0){String id=r.intent.equals("become_human")?"human":r.arg;String shortName=List.of("human","cube","puddle","ball","shell","wings","halo","claw").contains(id)?tr("wheel.omniparticles.short."+id):name;name=tr("wheel.omniparticles.short.combined",shortName,tr("wheel.omniparticles.short.coat."+pin.coat));}
        return Component.literal(name);}
    public static boolean triggerPin(int slot){Pin p=pin(slot);Row r=find(p.base);if(r==null||r.factory!=null||r.intent.equals("unsupported"))return false;
        if(!p.coat.isEmpty()){var actor=Minecraft.getInstance().player;if(actor==null)return false;
            String form="",skill="none";
            if(r.intent.equals("become_human"))form="human";else if(r.intent.equals("select_base_form"))form=r.arg;
            else if(r.intent.equals("combat")&&List.of("deconstruct","cannon","singularity").contains(r.arg)){form="human";skill=r.arg;}
            else if(r.intent.equals("special")&&ORGANS.contains(r.arg)){form=ClientMorphs.current(actor).form();if(BaseForm.byId(form)==null)form="human";skill=r.arg;}
            if(!form.isEmpty())return OmniInput.send("loadout",form+"/"+p.coat+"/"+skill,OmniIntents.Phase.TAP);}
        return OmniInput.send(r.intent,r.arg,OmniIntents.Phase.TAP);}
    private static String sizeLabel(String a){return a+"×";}
    @Override protected void init(){refresh();RoomView.request();StudyView.send("");OmniInput.send("wheel_pins","",OmniIntents.Phase.TAP);}
    private void section(String cat){if(cat.equals("forms"))StudyView.send("prices");category=cat;page=0;change=Util.getMillis();for(int i=0;i<4;i++)scene.replay("wheel/outer/slot"+i+"/spark");refresh();}
    private static boolean worn(String id){var p=Minecraft.getInstance().player;if(p==null)return false;var q=CombatAppearance.look(p);return q!=null&&switch(id){case "wings"->q.wingOn();case "halo"->q.haloOn();case "claw"->q.clawOn();default->false;};}
    private Row organ(String id){boolean remove=editing<0&&worn(id);String name=tr(ORG_NAME.get(id));return new Row(editing>=0?name:remove?tr("wheel.omniparticles.organ.remove",name):tr("wheel.omniparticles.organ.equip",name),"special",remove?"detach:"+id:id,id,null);}
    private static Row transferRow(){return new Row("wheel.omniparticles.transfer","transfer_aim","","swarm",null);}
    private List<Row> items(){var v=new ArrayList<Row>(); switch(category){
        case "forms"->{for(BaseForm form:BaseForm.values()){boolean human=form==BaseForm.HUMAN;v.add(row("form.omniparticles."+form.id(),human?"become_human":"select_base_form",human?"":form.id()));}}
        case "scale"->{boolean swell=HudStatus.client().surplus()>0;var comp=row("wheel.omniparticles.compress","swell_compress","");var purge=row("wheel.omniparticles.purge","swell_purge","");if(swell){v.add(purge);v.add(comp);}for(var preset:(swell?BodySizePreset.CYCLE:BodySizePreset.ASCENDING))v.add(row(sizeLabel(preset.id()),"set_body_size",preset.id()));if(!swell){v.add(comp);v.add(purge);}}
        case "combat"->{for(String id:List.of("deconstruct","cannon","singularity"))v.add(match("combat","combat",id,id));}
        case "mobility"->{v.add(match("mobility","special","tether","wheel.omniparticles.tether"));v.add(match("mobility","special","decoy","wheel.omniparticles.decoy"));v.add(new Row("wheel.omniparticles.scout","special","scout","scout",null));v.add(match("mobility","special","camouflage","wheel.omniparticles.camouflage"));v.add(transferRow());}
        case "mixture"->{for(String id:TYPES)v.add(match("elements","equip_element",id,id));v.add(pageRow("wheel.omniparticles.recipes","recipes","mixture"));}
        case "blocks","entities"->{for(var it:recents)v.add(new Row(it.title().getString(),"mimic_pin",it.pin(),category.equals("blocks")?"block":"entity",null));v.add(pageRow("wheel.omniparticles.catalog",category,"book"));}
        case "auto"->{v.add(new Row(RoomView.all()?"wheel.omniparticles.all_off":"wheel.omniparticles.all_on","auto","all","auto",null));v.add(pageRow("wheel.omniparticles.fine_settings","settings","auto"));}
    }return v;}
    private static long sequence;
    private static String editCoat="";
    /** Use the confirmed worn form/organ/combat and coat, not just the selected category. */
    public void pinCurrent(){var player=Minecraft.getInstance().player;if(player==null)return;var f=ClientMorphs.current(player);
        if(BaseForm.byId(f.form())==null){player.displayClientMessage(Component.translatable("wheel.omniparticles.base_required"),true);return;}
        String focus=HudStatus.client().focus();target=ORGANS.contains(focus)?"special:"+focus:f.form().equals("human")&&List.of("deconstruct","cannon","singularity").contains(focus)?"combat:"+focus:f.form().equals("human")?"become_human:":"select_base_form:"+f.form();
        editCoat=COATS.get(ElementPalette.coatCode(player));editing=-1;refresh();}
    private List<com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Row> recents=List.of();
    public void journal(com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Page p){if((category.equals("blocks")||category.equals("entities"))&&p.blocks()==category.equals("blocks")&&p.learnedOnly()&&p.index()==0){recents=p.rows().stream().filter(r->r.status()==com.whitecloud233.modid.omniparticles.mimic.MimicJournal.Status.LEARNED).limit(4).toList();refresh();}}
    /** Original Java-only intents not present on the eight stations remain accessible from the handbook. */
    public static List<Component> additionalActions(){return REG.values().stream().flatMap(List::stream).map(Row::title).map(Component::literal).map(c->(Component)c).toList();}
    private void refresh(){
        scene.visible("wheel",true);scene.visible("drawer",false);int cat=CATS.indexOf(category);
        options=items();int pages=Math.max(1,(options.size()+3)/4);page=Math.min(page,pages-1);
        scene.text("wheel/title",cat<0?tr("wheel.omniparticles.name"):tr(CAT_NAMES.get(cat)));scene.text("wheel/hint",!target.isEmpty()?tr("wheel.omniparticles.pin_choose"):editing>=0?tr("wheel.omniparticles.pin_edit_hint"):cat<0?tr("wheel.omniparticles.choose_category"):category.equals("forms")?tr("wheel.omniparticles.forms_hint"):category.equals("combat")?tr("wheel.omniparticles.combat_hint"):tr("wheel.omniparticles.standard_hint"));
        scene.text("wheel/center/caption",tr("wheel.omniparticles.grain_restore",HudStatus.client().grains()));
        scene.choose("wheel/body",cat<0?"full":"c"+cat);
        for(String c:CATS){boolean sel=c.equals(category);scene.visible("wheel/categories/"+c+"/selected",sel);scene.visible("wheel/categories/"+c+"/glyph",!sel);}
        scene.visible("wheel/rail_left",cat>=5);scene.visible("wheel/rail_right",cat>=0&&cat<5);
        WheelResearch.refresh(scene,editing>=0 || !target.isEmpty());
        for(int i=0;i<4;i++){var row=outer(i);String p="wheel/outer/slot"+i;scene.visible(p,row!=null);if(row!=null){scene.text(p+"/caption",WheelResearch.price(row.intent,row.arg,row.title()));scene.choose(p+"/icon",row.icon);scene.visible(p+"/unavailable",!enabled(row)||WheelResearch.locked(row.intent,row.arg,false));}}
        for(String a:List.of("prev","next"))scene.visible("wheel/outer_"+a,pages>1);
        scene.visible("wheel/pins",true);scene.text("wheel/pins/heading",!target.isEmpty()?tr("wheel.omniparticles.pin_target"):editing<0?tr("wheel.omniparticles.pin_team"):tr("wheel.omniparticles.pin_edit",editing+1));
        for(int i=0;i<3;i++){String p="wheel/pins/slot"+i;scene.text(p+"/caption",pinLabel(i).getString());scene.choose(p+"/icon",pinIcon(i));scene.choose(p+"/recipe_pip",pin(i).coat);scene.visible(p+"/editing",i==editing);}
        int equipped=0;for(String o:ORGANS){boolean on=worn(o);if(on)equipped++;String p="wheel/organs/"+o;scene.text(p+"/caption",organ(o).title());scene.visible(p+"/equipped",on);scene.visible(p+"/unavailable",!on&&!StudyView.unlocked(o));}
        scene.text("wheel/organs/heading",editing>=0?tr("wheel.omniparticles.organ_to_pin"):tr("wheel.omniparticles.organ_count",equipped,ORGANS.size()));
        scene.visible("wheel/elements",editing>=0);scene.visible("wheel/slot_actions",editing>=0);
        if(editing>=0){String c=pin(editing).coat;scene.text("wheel/elements/heading",tr("wheel.omniparticles.pin_element",editing+1));for(String e:COATS)scene.visible("wheel/elements/"+e+"/selected",c.isEmpty()?e.equals("none"):e.equals(c));scene.visible("wheel/slot_actions/use_current/unavailable",minecraft.player==null||BaseForm.byId(ClientMorphs.current(minecraft.player).form())==null);}
    }
    private boolean enabled(Row r){if(r.intent.equals("unsupported"))return false;if(r.intent.equals("swell_purge")||r.intent.equals("swell_compress"))return minecraft.player!=null&&BaseForm.byId(ClientMorphs.current(minecraft.player).form())!=null&&(!r.intent.equals("swell_purge")||HudStatus.client().stage()>=4);return !r.intent.equals("set_body_size")||minecraft.player!=null&&BaseForm.byId(ClientMorphs.current(minecraft.player).form())!=null;}
    private Row outer(int i){int index=page*4+i;return i>=0&&index<options.size()?options.get(index):null;}
    private void swing(){int i=CATS.indexOf(category);if(i<0)return;
        double[][] grid={{-43,-43,9},{0,-43,4},{43,-43,0},{43,0,-4},{43,43,-8},{0,43,-4},{-43,43,0},{-43,0,4}};
        double[] a=grid[i];double sx=(a[0]-a[1])*1.7*Math.cos(Math.PI/6),sy=(a[0]+a[1])*.85-(a[2]+2)*1.7,tx=sx< -1?-168:168;
        int count=Math.max(1,Math.min(4,options.size()-page*4));double top=-(count-1)*20.;
        double rem=Math.pow(.7,Math.max(0,(Util.getMillis()-change)*.030));if(rem<.001)rem=0;
        for(int k=0;k<6;k++){double ty=k==4?top-30:k==5?top+(count-1)*40+30:top+k*40;
            scene.offset(k==4?"wheel/outer_prev":k==5?"wheel/outer_next":"wheel/outer/slot"+k,tx+(sx-tx)*rem,ty+(sy-ty)*rem);}
    }
    private boolean eligiblePin(Row r){return r!=null&&r.factory==null&&!r.intent.equals("auto")&&!r.intent.equals("unsupported")&&!r.intent.equals("mimic_journal_select");}
    private void pinRequest(Row r){if(!eligiblePin(r))return;target=r.intent.equals("special")&&r.arg.startsWith("detach:")?"special:"+r.arg.substring(7):r.id();editCoat="";editing=-1;for(int i=0;i<3;i++)scene.replay("wheel/pins/slot"+i+"/spark");refresh();}
    private void activate(Row r){if(r==null || editing<0 && WheelResearch.locked(r.intent,r.arg,true))return;if(!enabled(r)){if(minecraft.player!=null)minecraft.player.displayClientMessage(Component.translatable("wheel.omniparticles.unavailable"),true);return;}
        if(r.factory!=null){minecraft.setScreen(r.factory.get());return;}
        if(r.intent.equals("auto")){RoomView.toggleAuto("all");return;}
        if(editing>=0&&eligiblePin(r)){save(editing,new Pin(r.id(),pin(editing).coat));scene.replay("wheel/pins/slot"+editing+"/spark");refresh();return;}
        if(r.intent.equals("combat")&&r.arg.equals(HudStatus.client().focus()))OmniInput.send("combat","off",OmniIntents.Phase.TAP);else OmniInput.send(r.intent,r.arg,OmniIntents.Phase.TAP);
        if(r.intent.equals("special")&&(ORGANS.contains(r.arg)||r.arg.startsWith("detach:"))){refresh();return;}
        onClose();
    }
    private Row entry(String h){if(h.startsWith("wheel/outer/slot"))return outer(h.charAt(h.length()-1)-'0');if(h.startsWith("wheel/organs/"))return organ(h.substring(h.lastIndexOf('/')+1));return null;}
    public void openCategory(String id) { if (CATS.contains(id)) section(id); }
    private void click(String h){
        if (h.equals("wheel/research") || h.equals("wheel/outfit")) {
            minecraft.setScreen(new StudyScreen(this,h.equals("wheel/outfit")));
            return;
        }
        if (h.equals("wheel/values") || h.equals("wheel/cooldowns")) {
            minecraft.setScreen(new TuningScreen(this,h.equals("wheel/cooldowns")));
            return;
        }
        if(h.equals("wheel/close")||h.equals("wheel/hub")){onClose();return;}
        if(h.equals("wheel/center")){activate(row("wheel.omniparticles.restore","restore",""));return;}
        if(h.startsWith("wheel/pins/slot")){int i=h.charAt(h.length()-1)-'0';if(!target.isEmpty()){assign(i,new Pin(target,editCoat));target="";editCoat="";editing=-1;scene.replay(h+"/spark");}
            else{editing=editing==i?-1:i;if(editing>=0&&category.isEmpty())section("forms");}refresh();return;}
        if(h.equals("wheel/outer_next")||h.equals("wheel/outer_prev")){int pages=Math.max(1,(options.size()+3)/4);page=Math.floorMod(page+(h.endsWith("next")?1:-1),pages);refresh();return;}
        if(h.startsWith("wheel/elements/")&&editing>=0){String v=h.substring(h.lastIndexOf('/')+1);save(editing,new Pin(pin(editing).base,v));refresh();return;}
        if(h.startsWith("wheel/slot_actions/")&&editing>=0){
            if(h.endsWith("done"))editing=-1;
            else if(h.endsWith("equip")){if(triggerPin(editing))onClose();}
            else if(minecraft.player!=null&&BaseForm.byId(ClientMorphs.current(minecraft.player).form())!=null){int slot=editing;pinCurrent();save(slot,new Pin(target,editCoat));target="";editCoat="";editing=slot;}
            refresh();return;}
        activate(entry(h));
    }
    @Override public void tick(){if(held!=null&&!fired&&Util.getMillis()-down>=500){fired=true;pinRequest(held);}if(minecraft.player!=null&&minecraft.player.tickCount%4==0)refresh();}
    @Override public void render(GuiGraphics g,int x,int y,float partial){swing();WheelResearch.feedback(scene);scene.render(g,width,height,x,y);}
    @Override public boolean mouseClicked(double x,double y,int b){String h=scene.hit(x,y);if(h.isEmpty())return false;
        if(b==1){pinRequest(entry(h));return true;}if(b!=0)return false;
        pressed=h;scene.pressed(h);down=Util.getMillis();pressX=x;pressY=y;fired=false;sectionDown=h.startsWith("wheel/categories/");held=entry(h);
        if(sectionDown){String c=h.substring(h.lastIndexOf('/')+1);recents=List.of();section(c);if(c.equals("blocks")||c.equals("entities"))OmniInput.send("mimic_journal",(c.equals("blocks")?"b":"e")+".recent.0.8.0."+Long.toUnsignedString(++sequence,36),OmniIntents.Phase.TAP);}return true;}
    @Override public boolean mouseReleased(double x,double y,int b){if(b!=0||pressed.isEmpty())return false;String h=scene.hit(x,y),old=pressed;pressed="";scene.pressed("");
        if(sectionDown){if(h.startsWith("wheel/outer/slot")&&Math.hypot(x-pressX,y-pressY)>=8)activate(entry(h));}
        else if(!fired&&old.equals(h)){if(held!=null&&Util.getMillis()-down>=500)pinRequest(held);else click(h);}held=null;sectionDown=false;fired=false;return true;}
    @Override public boolean keyPressed(int code,int scan,int mod){if(OmniInput.wheelKey(code,scan)){if(hasShiftDown())minecraft.setScreen(new JavaExtras(this));else onClose();return true;}return super.keyPressed(code,scan,mod);}
    @Override public boolean isPauseScreen(){return false;}
    private static final class JavaExtras extends Screen {
        final MorphWheel wheel;int page;
        JavaExtras(MorphWheel wheel){super(Component.translatable("wheel.omniparticles.extras"));this.wheel=wheel;}
        @Override protected void init(){var rows=REG.values().stream().flatMap(List::stream).toList();int n=Math.max(1,(height-60)/22),x=width/2-91;
            for(int i=0;i<n&&i+n*page<rows.size();i++){Row r=rows.get(i+n*page);addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable(r.label),b->{if(r.factory!=null)minecraft.setScreen(r.factory.get());else{OmniInput.send(r.intent,r.arg,OmniIntents.Phase.TAP);minecraft.setScreen(null);}}).bounds(x,19+i*22,182,20).build());}
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("‹"),b->{page=Math.floorMod(page-1,Math.max(1,(rows.size()+n-1)/n));rebuildWidgets();}).bounds(x,height-29,36,20).build());
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("wheel.omniparticles.back"),b->onClose()).bounds(x+42,height-29,98,20).build());
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal("›"),b->{page=(page+1)%Math.max(1,(rows.size()+n-1)/n);rebuildWidgets();}).bounds(x+146,height-29,36,20).build());}
        @Override public void onClose(){minecraft.setScreen(wheel);}
        @Override public boolean isPauseScreen(){return false;}
    }
    public double[] controlBounds(String id){return scene.bounds(id);} public boolean controlShown(String id){return scene.shown(id);}
}

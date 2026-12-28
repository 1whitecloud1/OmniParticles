package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import com.whitecloud233.modid.omniparticles.combat.HudSync;
import com.whitecloud233.modid.omniparticles.elements.*;
import com.whitecloud233.modid.omniparticles.elements.client.ElementPalette;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.BaseForm;
import com.whitecloud233.modid.omniparticles.mimic.MimicAppearance;
import com.whitecloud233.modid.omniparticles.mimic.client.MimicView;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import com.whitecloud233.modid.omniparticles.settings.client.LayoutPrefs;
import com.whitecloud233.modid.omniparticles.study.client.StudyHud;
import com.whitecloud233.modid.omniparticles.study.client.StudyView;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.*;

@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class MorphHud {
    static BedrockUiScene canvas=new BedrockUiScene("hud");
    private static final List<String> BASE=List.of("cube","ball","ribbon","paper","sand","shell","swarm","puddle");
    private static final String[][] CONTROLS={
        {"hud.omniparticles.action.roll","hud.omniparticles.action.ball_lock","charge","toggle"},
        {"hud.omniparticles.action.launch","hud.omniparticles.action.brake","charge","recall"},
        {"hud.omniparticles.action.ribbon_lunge","hud.omniparticles.action.ribbon_tie","cast","deploy"},
        {"hud.omniparticles.action.wall","hud.omniparticles.action.edge","surface_toggle","toggle"},
        {"hud.omniparticles.action.dust","hud.omniparticles.action.burrow","dust","surface_toggle"},
        {"hud.omniparticles.action.guard","hud.omniparticles.action.burst","guard","burst"},
        {"hud.omniparticles.action.sting","hud.omniparticles.action.worker","throw","burst"},
        {"hud.omniparticles.action.douse","hud.omniparticles.action.spread","burst","surface_toggle"}
    };
    private static final Map<String,String[]> SKILLS=Map.ofEntries(
        Map.entry("wings",new String[]{"hud.omniparticles.action.feathers","hud.omniparticles.action.gust","feather_burst","wing_gust"}),
        Map.entry("halo",new String[]{"hud.omniparticles.action.mark_volley","hud.omniparticles.action.guard_field","prism_mark","toggle_mode"}),
        Map.entry("claw",new String[]{"hud.omniparticles.action.claw_sweep","hud.omniparticles.action.claw_pull","charge_start","claw_secondary"}),
        Map.entry("deconstruct",new String[]{"hud.omniparticles.action.beam","hud.omniparticles.action.shatter","beam_on","shatter"}),
        Map.entry("cannon",new String[]{"hud.omniparticles.action.cannon","hud.omniparticles.action.lift","fire","lift"}),
        Map.entry("singularity",new String[]{"hud.omniparticles.action.black_hole","hud.omniparticles.action.antigravity","cast","antigrav"}),
        Map.entry("tether",new String[]{"hud.omniparticles.action.tether","","cast",""}),
        Map.entry("decoy",new String[]{"hud.omniparticles.action.decoy","","deploy",""}),
        Map.entry("camouflage",new String[]{"hud.omniparticles.action.camouflage","","toggle",""}),
        Map.entry("scout",new String[]{"hud.omniparticles.action.scout","","scout",""})
    );
    private static final String[] CHAIN={"", "hud.omniparticles.phase.1", "hud.omniparticles.phase.2",
            "hud.omniparticles.phase.3", "hud.omniparticles.phase.4", "hud.omniparticles.phase.5"};
    private static boolean expanded;private static int prevGrains=-1,prevRank;private static String prevTitle="";
    private static final Map<String,long[]> GEO=Map.of("toggle",new long[]{-130,-116,28,30},"primary",new long[]{-132,-56,32,32},"secondary",new long[]{-156,-88,26,26},"morph",new long[]{-172,-52,24,24},"focus",new long[]{-209,-52,24,24},"quick_toggle",new long[]{-118,-139,12,12},"quick0",new long[]{-158,-112,18,20},"quick1",new long[]{-155,-136,18,20},"quick2",new long[]{-136,-150,18,20},"return",new long[]{-200,-62,22,22});
    private static String pressed="",route="";private static long since;private static double downX,downY,liveX,liveY;
    private MorphHud(){}
    @Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Input {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){OmniInput.registerLocal("hud_pointer",GLFW.GLFW_KEY_LEFT_ALT,()->Minecraft.getInstance().setScreen(new Pointer()));OmniInput.registerLocal("hud_quick",GLFW.GLFW_KEY_UNKNOWN,MorphHud::expand);OmniInput.registerLocal("hud_focus",GLFW.GLFW_KEY_K,MorphHud::focus);}
    }
    @SubscribeEvent public static void clear(ClientPlayerNetworkEvent.LoggingOut e){canvas=new BedrockUiScene("hud");prevGrains=-1;prevRank=0;prevTitle="";expanded=false;pressed="";route="";}
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){var mc=Minecraft.getInstance();if(mc.player==null||mc.options.hideGui||mc.screen!=null)return;
        draw(event.getGuiGraphics(),mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight(),-10000,-10000);}
    static void expand(){expanded=!expanded;if(expanded)for(int i=0;i<3;i++)canvas.replay("panel/quick"+i+"/spark");}
    private static String title(MorphState f,HudSync.State status){
        var p=Minecraft.getInstance().player;int code=ElementPalette.coatCode(p);
        if(StudyView.casting())return I18n.get("study.omniparticles.awake."+StudyView.data().getString("cast"));
        String label=MorphWheel.formName(f.form());
        var sample=MimicView.sample(p);if(sample!=null)label=MimicAppearance.label(sample).getString();
        if (!status.focus().isEmpty() && ("human".equals(f.form()) || MorphWheel.ORGANS.contains(status.focus())))
            label = HudText.skill(status.focus(), label);
        if (BaseForm.byId(f.form()) != null && code > 0) {
            String coat = code == 7 ? "hud.omniparticles.free" :
                    VariantNames.name(f.form(), Element.byId(MorphWheel.COATS.get(code)).orElseThrow());
            if (!coat.isEmpty()) label = I18n.get("hud.omniparticles.coated", label, HudText.label(coat));
        }
        return label;
    }
    private static String[] style(MorphState f,HudSync.State status){
        if (StudyView.controls()) return StudyHud.actions();
        if(TransferControls.travelling())return new String[]{"","","",""};
        if(TransferControls.aiming())return new String[]{TransferControls.distance()>=0?"hud.omniparticles.action.confirm":"hud.omniparticles.action.aim","hud.omniparticles.action.cancel","transfer","recall"};
        int i=BASE.indexOf(f.form());String[] t;
        if(i>=0&&!MorphWheel.ORGANS.contains(status.focus())){t=CONTROLS[i].clone();String s=f.style();if(i==0&&s.equals("braced"))t[1]="hud.omniparticles.action.ball_unlock";
            if(i==3&&s.equals("wall"))t[0]="hud.omniparticles.action.unfold";if(i==3&&s.equals("edge"))t[1]="hud.omniparticles.action.unfold";if(i==4&&s.equals("buried"))t[1]="hud.omniparticles.action.emerge";if(i==7&&(s.equals("spread")||s.equals("surf"))){t[0]="hud.omniparticles.action.surf";t[1]="hud.omniparticles.action.retract";}return t;}
        t=SKILLS.get(status.focus());if(t!=null){t=t.clone();var gear=CombatAppearance.look(Minecraft.getInstance().player);if(status.focus().equals("scout")&&com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.active()){boolean valid=com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.validLanding();return new String[]{valid?"hud.omniparticles.action.reform":"hud.omniparticles.action.blocked",com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.phase()==1?"hud.omniparticles.action.mark":"",valid?"transfer":"","mark"};}String phase=status.buttons().phase();
            switch(status.focus()){
                case "wings"->{if(phase.equals("coast_recall")){t[1]="hud.omniparticles.action.glide_recall";t[3]="wing_gust";}else if(phase.equals("coast")){t[1]="hud.omniparticles.action.glide";t[3]="wing_gust";}else if(phase.equals("recall")){t[1]="hud.omniparticles.action.recall";t[3]="feather_recall";}}
                case "halo"->{if(phase.equals("guard")||gear!=null&&gear.guard())t[1]="hud.omniparticles.action.attack_field";}
                case "singularity"->{if(phase.equals("flight")||phase.equals("pull")){t[0]="hud.omniparticles.action.pull";t[2]="";t[1]="hud.omniparticles.action.detonate";t[3]="detonate";}}
                case "tether"->{if(phase.equals("swing")||phase.equals("pull")||phase.equals("zip")){t[0]="hud.omniparticles.action.release";t[2]="release_rope";if(!phase.equals("zip")){t[1]="hud.omniparticles.action.reel";t[3]="reel";}}}
                case "decoy"->{if(phase.equals("live")||phase.equals("swap")){t[0]="hud.omniparticles.action.recall_swap";t[2]="recall";if(phase.equals("live")){t[1]="hud.omniparticles.action.swap";t[3]="swap";}}}
            }return t;}
        if(f.form().equals("native"))return new String[]{"hud.omniparticles.action.human","hud.omniparticles.action.mimic","human","scan"};
        if(f.form().equals("block")||f.form().equals("entity"))return new String[]{"hud.omniparticles.action.use","hud.omniparticles.action.secondary","use","skill"};
        return new String[]{"hud.omniparticles.action.use","hud.omniparticles.action.mimic","use","scan"};
    }
    private static List<String> focuses(){var p=Minecraft.getInstance().player;if(p==null||BaseForm.byId(ClientMorphs.current(p).form())==null)return List.of();
        var g=CombatAppearance.look(p);var flags=new ArrayList<String>();flags.add("body");if(g!=null){if(g.wingOn())flags.add("wings");if(g.haloOn())flags.add("halo");if(g.clawOn())flags.add("claw");}
        if(!HudStatus.client().main().isEmpty()&&ClientMorphs.current(p).form().equals("human"))flags.add(HudStatus.client().main());return flags.size()>1?flags:List.of();}
    private static String next(){var f=focuses();if(f.isEmpty())return "";String current=HudStatus.client().focus();if(f.contains(HudStatus.client().main())){if(!current.equals(HudStatus.client().main()))return HudStatus.client().main();String last=HudStatus.client().lastOrgan();return f.contains(last)?last:"body";}return f.get((Math.max(0,f.indexOf(current))+1)%f.size());}
    static void focus(){if(!TransferControls.aiming()&&!TransferControls.travelling()&&!next().isEmpty())OmniInput.send("focus_skill","next",Phase.TAP);}
    private static void draw(GuiGraphics g,int w,int h,double mx,double my){
        var mc=Minecraft.getInstance();if(mc.player==null)return;var p=mc.player;var f=ClientMorphs.current(p);var s=HudStatus.client();var q=CombatAppearance.look(p);
        String label=title(f,s);if(!prevTitle.equals(label)){if(!prevTitle.isEmpty()){canvas.replay("panel/badge_sweep");canvas.replay("panel/toggle/flash");}prevTitle=label;}canvas.text("panel/badge",label);
        boolean swell=s.stage()>0;int total=s.grains()+(swell?s.surplus():0);
        if(prevGrains>=0&&total!=prevGrains){String flash="panel/grains_"+(total>prevGrains?"gain":"loss");canvas.visible(flash,true);canvas.replay(flash);}prevGrains=total;
        canvas.choose("panel/grain_cube","l"+Math.max(0,Math.min(12,(s.grains()+143)/144)));canvas.visible("panel/grain_cube",!swell);canvas.visible("panel/grain_flow",swell);canvas.visible("panel/grain_spill",swell);canvas.visible("panel/grain_loose",!swell&&s.grains()<1728);
        canvas.text("panel/grains",s.grains()+"/1728");canvas.visible("panel/grains",!swell);canvas.visible("panel/grains_storm",swell);
        if (swell) canvas.text("panel/grains_storm", I18n.get("hud.omniparticles.storm",
                String.format(Locale.ROOT, "%,d", total), s.stage()));
        canvas.visible("panel/compressed",swell&&s.compressed());
        canvas.clip("panel/mass",1-s.mass()/100.);canvas.visible("panel/critical",q!=null&&q.critical());
        boolean critical=q!=null&&q.critical();canvas.visible("panel/alert",critical);canvas.visible("panel/alert_plate",critical);canvas.text("panel/alert",HudText.label("hud.omniparticles.critical"));
        int rank=s.rank();boolean combo=rank>0&&rank<CHAIN.length&&!f.nativeBody();canvas.visible("panel/morph_chain",combo);
        if(combo){canvas.text("panel/morph_chain/rank",I18n.get("hud.omniparticles.chain", HudText.label(CHAIN[rank])));canvas.clip("panel/morph_chain/chain_bar",1-s.chainLeft()/80.);canvas.visible("panel/morph_chain/max_glow",rank>=5);if(rank>prevRank)canvas.replay("panel/morph_chain/flash");}prevRank=rank;
        var actions=style(f,s);
        for(int i=0;i<2;i++){String name=i==0?"primary":"secondary",key="panel/"+name;canvas.visible(key,!actions[i].isEmpty());canvas.text(key+"/caption",StudyHud.caption(i,HudText.label(actions[i])));canvas.choose(key+"/icon",actions[i+2]);canvas.visible(key+"/unavailable",!actions[i].isEmpty()&&actions[i+2].isEmpty());
            var input=OmniInput.binding(name);boolean active=(key.equals(pressed)||input!=null&&input.isDown());canvas.visible(key+"/pulse",active);int remaining=i==0?s.buttons().primaryTicks():s.buttons().secondaryTicks(),budget=i==0?s.buttons().primaryTotal():s.buttons().secondaryTotal();if(StudyView.controls()){remaining=StudyView.casting()&&i==0?StudyView.left("skill"):0;budget=i==0?12:0;}
            canvas.clip(key+"/cooldown",!TransferControls.aiming()&&budget>0?1-Math.min(1,remaining/(double)budget):1);
            canvas.clip(key+"/hold",TransferControls.aiming()||!key.equals(pressed)?1:1-Math.min(1,(Util.getMillis()-since)/500.));}
        boolean mt=!StudyView.controls()&&LayoutPrefs.touch()&&!actions[3].equals("scan")&&!TransferControls.aiming()&&!TransferControls.travelling();
        canvas.visible("panel/morph",mt);
        if (mt) canvas.text("panel/morph/caption",HudText.label("hud.omniparticles.action.mimic"));
        canvas.choose("panel/morph/icon","scan");
        String next=StudyView.controls()||TransferControls.aiming()||TransferControls.travelling()?"":next();
        canvas.visible("panel/focus",!next.isEmpty());
        boolean guided=pressed.equals("panel/focus")&&!next.isEmpty();
        canvas.visible("panel/focus_guide",guided);
        if (guided) {
            List<String> present=focuses();
            double dx=liveX-downX,dy=liveY-downY;
            String pick=Math.hypot(dx,dy)<16?"":List.of("wings","claw","body","halo").get(Math.floorMod((int)Math.floor(Math.atan2(dx,-dy)*2/Math.PI+.5),4));
            for (String id:List.of("wings","claw","body","halo")) {
                canvas.visible("panel/focus_guide/"+id,present.contains(id));
                canvas.visible("panel/focus_guide/"+id+"/selected",pick.equals(id));
            }
            canvas.text("panel/focus_guide/hint", pick.isEmpty() ? HudText.label("hud.omniparticles.focus.cycle") :
                    present.contains(pick) ? HudText.focus(pick,true) : HudText.label("hud.omniparticles.focus.unavailable"));
        }
        if (!next.isEmpty()) {
            canvas.choose("panel/focus/icon",next.equals("body")?f.form():next);
            canvas.text("panel/focus/caption",HudText.focus(next,LayoutPrefs.touch()));
        }
        boolean scouting=com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.active();
        canvas.visible("panel/return",scouting);
        canvas.visible("panel/distance",scouting);
        canvas.visible("panel/countdown",scouting);
        if (scouting) {
            canvas.text("panel/distance",HudText.distance(com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.distance()));
            canvas.text("panel/countdown",HudText.countdown(com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.remainingTicks()));
        }
        if (TransferControls.aiming()) {
            double metres=TransferControls.distance();
            canvas.visible("panel/distance",metres>=0);
            if (metres>=0) canvas.text("panel/distance",HudText.distance(metres));
        }
        for(String ctl:List.of("scout_pad","scout_up","scout_down"))canvas.visible("panel/"+ctl,scouting&&LayoutPrefs.touch());
        boolean showQuick=LayoutPrefs.enabled("show_quick")&&!StudyView.casting();canvas.visible("panel/quick_toggle",showQuick);canvas.visible("panel/quick_toggle/glyph_open",!expanded);canvas.visible("panel/quick_toggle/glyph_close",expanded);
        for(int i=0;i<3;i++){String key="panel/quick"+i;canvas.visible(key,showQuick&&expanded);if(showQuick&&expanded){canvas.text(key+"/caption",MorphWheel.pinLabel(i).getString());canvas.choose(key+"/icon",MorphWheel.pinIcon(i));canvas.choose(key+"/recipe_pip",MorphWheel.pin(i).coat);}}
        double size=LayoutPrefs.number("size"),dx=LayoutPrefs.number("offset_x"),dy=LayoutPrefs.number("offset_y");if(size<=0)size=1;
        for(var e:GEO.entrySet()){long[] a=e.getValue();String k="panel/"+e.getKey();canvas.size(k,a[2]*size,a[3]*size);canvas.offset(k,a[0]+dx,a[1]+dy);}
        StudyHud.render(canvas);
        canvas.render(g,w,h,mx,my);
    }
    public static class Pointer extends Screen{
        private final HudGestures gestures=new HudGestures();
        private long aimSession;private boolean aimConfirm;
        @Override public void tick(){gestures.tick();}
        public Pointer(){super(Component.translatable("hud.omniparticles.title"));}
        @Override public void render(GuiGraphics g,int x,int y,float t){draw(g,width,height,x,y);}
        public double[] controlBounds(String path){return canvas.bounds(path);}
        public boolean controlShown(String path){return canvas.shown(path);}
        @Override public boolean isPauseScreen(){return false;}
        @Override public boolean mouseClicked(double x,double y,int button){if(button!=0||minecraft.player==null)return false;String h=canvas.hit(x,y);
            if(h.isEmpty()){onClose();return true;}pressed=h;downX=liveX=x;downY=liveY=y;since=Util.getMillis();canvas.pressed(h);gestures.down(h,x,y);
            if(TransferControls.aiming()&&(h.equals("panel/primary")||h.equals("panel/secondary"))){aimSession=TransferControls.session();aimConfirm=h.endsWith("/primary");route="";return true;}
            if(h.startsWith("panel/scout_")){scout(h,x,y);return true;}
            var f=ClientMorphs.current(minecraft.player);var style=style(f,HudStatus.client());
            route=StudyView.controls() && (h.equals("panel/primary")||h.equals("panel/secondary"))?h.substring(6):switch(h){case "panel/primary"->style[2].isEmpty()?"":f.nativeBody()?"become_human":"primary";case "panel/secondary"->style[3].isEmpty()?"":style[3].equals("scan")?"mimic_scan":"secondary";case "panel/morph"->"mimic_scan";default->"";};
            if(!route.isEmpty())OmniInput.send(route,"",Phase.PRESS);return true;}
        private void scout(String h,double x,double y){
            int bits=0;if(h.endsWith("_up"))bits=16;else if(h.endsWith("_down"))bits=32;else{
                double[] r=canvas.bounds(h);double dx=(x-r[0]-r[2]/2)/Math.max(1,r[2]/2),dy=(y-r[1]-r[3]/2)/Math.max(1,r[3]/2);
                if(dy<-.2)bits|=1;if(dy>.2)bits|=2;if(dx<-.2)bits|=4;if(dx>.2)bits|=8;}
            com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.hudInput(bits);}
        @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){if(b!=0||pressed.isEmpty())return false;liveX=x;liveY=y;
            if(pressed.startsWith("panel/scout_")){scout(pressed,x,y);return true;}
            if(gestures.move(x,y)&&!route.isEmpty()){OmniInput.send(route,"",Phase.CANCEL);route="";}return true;}
        @Override public boolean mouseReleased(double x,double y,int button){if(button!=0||pressed.isEmpty())return false;String h=canvas.hit(x,y),was=pressed;pressed="";canvas.pressed("");
            boolean consumed=gestures.up(x,y);boolean within=!gestures.cancelled()&&(h.equals(was)||gestures.acceptsOutside());
            if(aimSession!=0){long session=aimSession;aimSession=0;if(within&&!consumed)TransferControls.finish(aimConfirm,session);return true;}
            if(was.startsWith("panel/scout_")){com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.hudInput(0);return true;}
            if(!route.isEmpty()){OmniInput.send(route,"",within&&!consumed?Phase.RELEASE:Phase.CANCEL);route="";}
            else if(!consumed&&!gestures.cancelled()&&was.equals(h)){if(h.equals("panel/awaken"))OmniInput.send("awaken","",Phase.TAP);else if(h.equals("panel/track/skip"))StudyView.send("seen");else if(h.equals("panel/toggle"))minecraft.setScreen(new MorphWheel());else if(h.equals("panel/quick_toggle"))expand();else if(h.matches("panel/quick[0-2]"))MorphWheel.triggerPin(h.charAt(h.length()-1)-'0');else if(h.equals("panel/focus"))focus();else if(h.equals("panel/return"))OmniInput.send("special_recall","",Phase.TAP);}return true;}
        @Override public boolean keyPressed(int c,int s,int m){var k=OmniInput.binding("hud_pointer");if(k!=null&&k.matches(c,s)){onClose();return true;}return super.keyPressed(c,s,m);}
        @Override public void removed(){aimSession=0;gestures.cancel();com.whitecloud233.modid.omniparticles.client.ScoutPilotClient.hudInput(0);if(!route.isEmpty())OmniInput.send(route,"",Phase.CANCEL);pressed="";route="";canvas.pressed("");}
    }
}

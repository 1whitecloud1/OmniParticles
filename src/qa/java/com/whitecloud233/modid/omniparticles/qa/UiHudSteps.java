package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.Config;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

public final class UiHudSteps {
    private static String old="";
    private static final java.util.Set<Integer> SHOTS=java.util.Set.of(3,14,27,43,57,74,92,108,122,148,173);
    public static boolean captureAt(int t){return SHOTS.contains(t);}
    private static void check(boolean ok,String why){LoggerFactory.getLogger("OmniUiHud").info("OMNI_UI_HUD_CHECK {} {}",ok?"PASS":"FAIL",why);if(!ok)throw new IllegalStateException(why);}
    private static MorphWheel wheel(Minecraft mc){if(!(mc.screen instanceof MorphWheel w))throw new IllegalStateException("wheel is not the actual current screen");return w;}
    private static void open(Minecraft mc){if(mc.screen!=null)mc.screen.onClose();if(mc.isWindowActive()){KeyMapping.click(OmniInput.wheel().getKey());}
        else{LoggerFactory.getLogger("OmniUiHud").info("OMNI_UI_HUD input=screen_open_fallback focus=false");mc.setScreen(new MorphWheel());}}
    private static void press(Minecraft mc,String path,int button,boolean release){
        var w=wheel(mc);double[] b=w.controlBounds(path);check(w.controlShown(path)&&b[2]>0&&b[3]>0,"visible hit area "+path);
        double x=b[0]+b[2]/2,y=b[1]+b[3]/2;check(w.mouseClicked(x,y,button),"mouse down "+path);if(release&&button==0)check(w.mouseReleased(x,y,button),"mouse up "+path);}
    private static void click(Minecraft mc,String path){press(mc,path,0,true);}
    private static void hud(Minecraft mc,String path){if(!(mc.screen instanceof MorphHud.Pointer w))throw new IllegalStateException("HUD pointer missing");
        double[] b=w.controlBounds(path);double x=b[0]+b[2]/2,y=b[1]+b[3]/2;check(b[2]>0&&w.mouseClicked(x,y,0)&&w.mouseReleased(x,y,0),"HUD click "+path);}
    public static void step(Minecraft mc,int t){
        switch(t){
            case 0->{mc.options.hideGui=false;old=MorphWheel.slotValue(0);LoggerFactory.getLogger("OmniUiHud").info("OMNI_UI_METRICS pixels={}x{} gui={}x{}",mc.getWindow().getWidth(),mc.getWindow().getHeight(),mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());}
            case 7->open(mc);
            case 18->click(mc,"wheel/categories/forms");
            case 28->{check(wheel(mc).controlShown("wheel/body/c0"),"selected station carves centre");click(mc,"wheel/outer_next");}
            case 45->click(mc,"wheel/outer_next");
            case 59->{press(mc,"wheel/outer/slot0",1,false);click(mc,"wheel/pins/slot0");check(MorphWheel.slotValue(0).startsWith("select_base_form:shell"),"pin persisted eligible actual ninth form");}
            case 64->click(mc,"wheel/outer/slot0");
            case 76->{check(ClientMorphs.current(mc.player).form().equals("shell"),"ninth form selected through actual screen, server snapshot returned");open(mc);}
            case 86->click(mc,"wheel/pins/slot0");
            case 96->{check(wheel(mc).controlShown("wheel/elements"),"slot editing reveals authored element palette");click(mc,"wheel/elements/none");click(mc,"wheel/slot_actions/done");}
            case 100->click(mc,"wheel/categories/combat");
            case 110->click(mc,"wheel/categories/mixture");
            case 124->click(mc,"wheel/categories/scale");
            case 132->click(mc,"wheel/outer/slot1");
            case 140->{if(mc.screen!=null)mc.screen.onClose();if(mc.isWindowActive()&&OmniInput.binding("hud_pointer")!=null)KeyMapping.click(OmniInput.binding("hud_pointer").getKey());else mc.setScreen(new MorphHud.Pointer());}
            case 145->hud(mc,"panel/quick_toggle");
            case 151->hud(mc,"panel/quick0");
            case 157->hud(mc,"panel/toggle");
            case 167->click(mc,"wheel/categories/auto");
            case 176->{check(wheel(mc).controlShown("wheel/outer/slot1"),"automatic preferences entry");click(mc,"wheel/center");}
            case 184->{check(ClientMorphs.current(mc.player).nativeBody(),"centre restore received server-side and replicated");MorphWheel.replaceSlot(0,old);LoggerFactory.getLogger("OmniUiHud").info("OMNI_UI_HUD_DONE");}
        }
    }
}
package com.whitecloud233.modid.omniparticles.qa;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.client.ui.MorphHud;
import com.whitecloud233.modid.omniparticles.client.ui.TransferControls;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** SHADER_TRANSFER uses its isolated real world/floor. No setScreen shortcut or packet injection.
 * The scenario owner establishes the safe test arena/aim and verifies server travel separately. */
public final class TransferWheelSteps {
    private static void check(boolean ok,String label){LoggerFactory.getLogger("OmniTransferUI").info("OMNI_TRANSFER_UI {} {}",ok?"PASS":"FAIL",label);if(!ok)throw new IllegalStateException(label);}
    private static void key(KeyMapping k){KeyMapping.click(k.getKey());}
    private static MorphWheel wheel(Minecraft mc){if(mc.screen instanceof MorphWheel w)return w;throw new IllegalStateException("actual wheel not open");}
    private static MorphHud.Pointer pointer(Minecraft mc){if(mc.screen instanceof MorphHud.Pointer p)return p;throw new IllegalStateException("actual HUD pointer not open");}
    private static void click(Minecraft mc,String id){var w=wheel(mc);double[] box=w.controlBounds(id);check(w.controlShown(id)&&box[2]>0&&box[3]>0,"real wheel button "+id);
        double x=box[0]+box[2]/2,y=box[1]+box[3]/2;check(w.mouseClicked(x,y,0)&&w.mouseReleased(x,y,0),"press and release "+id);}
    public static void step(Minecraft mc,int t){
        switch(t){
            case 18,75->{check(mc.screen==null&&mc.isWindowActive(),"focused native world for R");key(OmniInput.wheel());}
            case 27,82->click(mc,"wheel/categories/mobility");
            case 39,91->click(mc,"wheel/outer_next");
            case 49,100->click(mc,"wheel/outer/slot0");
            case 57->{check(mc.screen==null&&TransferControls.aiming()&&TransferControls.distance()>=0,"actual second-page transfer starts a valid preview");key(OmniInput.binding("hud_pointer"));}
            case 62->{var h=pointer(mc);check(h.controlShown("panel/primary/icon/transfer")&&h.controlShown("panel/secondary/icon/recall")&&h.controlShown("panel/distance")&&!h.controlShown("panel/morph"),"authored confirm/cancel glyphs and the validated distance appear; no scan competing");
                var b=h.controlBounds("panel/secondary");double x=b[0]+b[2]/2,y=b[1]+b[3]/2;
                check(TransferControls.aiming()&&b[2]>0&&h.mouseClicked(x,y,0)&&h.mouseReleased(x,y,0),"original touch B cancels preview");}
            case 70->{check(!TransferControls.aiming()&&!TransferControls.travelling(),"preview ended without travelling on cancel");
                var k=OmniInput.binding("hud_pointer");check(pointer(mc).keyPressed(k.getKey().getValue(),0,0),"close pointer with actual key");}
            case 108->check(mc.screen==null&&TransferControls.aiming()&&TransferControls.distance()>=0,"second entry obtains a fresh valid target");
            case 116->{check(mc.screen==null&&mc.isWindowActive()&&TransferControls.aiming()&&TransferControls.distance()>=0,"J confirms the current preview on real binding");key(OmniInput.binding("secondary"));}
        }
    }
    private TransferWheelSteps(){}
}

package com.whitecloud233.modid.omniparticles.settings.client;

import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Original camera.py pull curve. Update on logical time, never one easing step per rendered frame.
 * Forge still clips the full orbit radius against ordinary blocks. */
@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class SwellCamera {
    private static LocalPlayer player;private static double prev,next;
    private SwellCamera(){}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();var p=mc.player;
        if(p!=player){prev=next=0;player=p;}
        if(p==null||p!=mc.getCameraEntity()||mc.options.getCameraType().isFirstPerson()){prev=next=0;return;}
        var state=ClientMorphs.current(p);
        if(state.nativeBody()){prev=next=0;return;}
        String mode=LayoutPrefs.text("swell_camera");if(mode.equals("off")){prev=next=0;return;}
        double over=Math.max(0,Forms.effectiveScale(p,state)-1),target=mode.equals("classic")?4*over:2.6*Math.pow(over,.75);
        double factor=1-Math.pow(1-(mode.equals("classic")?.28:.12),1.5);
        prev=next;next=Math.abs(target-next)<.001?target:next+(target-next)*factor;
    }
    public static double extra(){var mc=Minecraft.getInstance();return player!=null&&mc.getCameraEntity()==player&&player==mc.player?
        Mth.lerp(Mth.clamp(mc.getFrameTime(),0,1),prev,next):0;}
}

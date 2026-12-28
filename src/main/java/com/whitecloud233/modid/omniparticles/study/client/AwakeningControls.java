package com.whitecloud233.modid.omniparticles.study.client;

import net.neoforged.neoforge.client.event.ClientTickEvent;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Only the remappable world attack key controls the cast's basic attack. */
@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class AwakeningControls {
    private static boolean pressed, click;
    private static int renewal;
    private static long serial;
    private AwakeningControls() {}

    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack() || !StudyView.casting() || Minecraft.getInstance().screen != null) return;
        e.setSwingHand(false);
        e.setCanceled(true);
        click=true;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        long next = StudyView.data().getLong("serial");
        if (serial!=next || mc.screen!=null || !mc.isWindowActive() || mc.player==null) {
            if (pressed) OmniInput.send("awake_basic",Long.toString(serial),Phase.CANCEL);
            pressed=false;
            serial=next;
            if (mc.screen!=null || !mc.isWindowActive() || mc.player==null) { click=false; return; }
        }
        if (serial==0) { click=false; return; }
        boolean down = mc.options.keyAttack.isDown();
        if (!pressed && (click || down)) {
            pressed = OmniInput.send("awake_basic",Long.toString(serial),Phase.PRESS);
            renewal = 4;
        } else if (pressed && down && --renewal <= 0) {
            OmniInput.send("awake_basic",Long.toString(serial),Phase.TAP);
            renewal = 4;
        }
        if (pressed && !down) {
            OmniInput.send("awake_basic",Long.toString(serial),Phase.RELEASE);
            pressed=false;
        }
        click=false;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { pressed=click=false; serial=0; }
}

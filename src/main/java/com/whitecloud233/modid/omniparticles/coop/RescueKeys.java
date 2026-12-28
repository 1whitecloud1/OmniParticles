package com.whitecloud233.modid.omniparticles.coop;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

@net.neoforged.fml.common.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class RescueKeys {
    private RescueKeys(){}
    @SubscribeEvent public static void registerRescueKey(RegisterKeyMappingsEvent e) {
        OmniInput.register("coop_tow",GLFW.GLFW_KEY_APOSTROPHE,"coop_tow");
    }
}

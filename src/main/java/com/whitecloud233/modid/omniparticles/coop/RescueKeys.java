package com.whitecloud233.modid.omniparticles.coop;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class RescueKeys {
    private RescueKeys(){}
    @SubscribeEvent public static void registerRescueKey(RegisterKeyMappingsEvent e) {
        OmniInput.register("coop_tow",GLFW.GLFW_KEY_APOSTROPHE,"coop_tow");
    }
}

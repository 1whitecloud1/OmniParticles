package com.whitecloud233.modid.omniparticles.elements.client;

import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT)
public final class ElementWheelClient {
    private ElementWheelClient() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MorphRenderer.registerTint(ElementPalette::color);
            MorphWheel.register("elements", "element.omniparticles.wheel.steam", "equip_element", "steam");
            MorphWheel.register("elements", "element.omniparticles.wheel.storm", "equip_element", "storm");
            MorphWheel.register("elements", "element.omniparticles.wheel.pulse", "equip_element", "pulse");
            MorphWheel.register("elements", "element.omniparticles.wheel.lantern", "equip_element", "lantern");
            MorphWheel.register("elements", "element.omniparticles.wheel.water", "equip_element", "water");
            MorphWheel.register("elements", "element.omniparticles.wheel.amber", "equip_element", "amber");
            MorphWheel.register("elements", "element.omniparticles.wheel.sample_shell", "equip_element", "sample_shell");
            MorphWheel.register("elements", "element.omniparticles.wheel.sample_core", "equip_element", "sample_core");
            MorphWheel.register("elements", "element.omniparticles.wheel.burst", "element_burst", "");
            MorphWheel.register("elements", "element.omniparticles.wheel.compress", "swell_compress", "");
            MorphWheel.register("elements", "wheel.omniparticles.purge", "swell_purge", "");
            MorphWheel.register("elements", "element.omniparticles.wheel.clear", "equip_element", "clear");
        });
    }
}

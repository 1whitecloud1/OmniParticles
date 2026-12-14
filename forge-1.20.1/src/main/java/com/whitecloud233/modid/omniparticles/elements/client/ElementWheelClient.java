package com.whitecloud233.modid.omniparticles.elements.client;

import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.client.render.MorphRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "omniparticles", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ElementWheelClient {
    private ElementWheelClient() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MorphRenderer.registerTint(ElementPalette::color);
            MorphWheel.register("elements", "蒸汽冰火", "equip_element", "steam");
            MorphWheel.register("elements", "磁暴防爆", "equip_element", "storm");
            MorphWheel.register("elements", "脉冲弹跳", "equip_element", "pulse");
            MorphWheel.register("elements", "萤火树人", "equip_element", "lantern");
            MorphWheel.register("elements", "深海压力", "equip_element", "water");
            MorphWheel.register("elements", "琥珀晶振", "equip_element", "amber");
            MorphWheel.register("elements", "取样外皮", "equip_element", "sample_shell");
            MorphWheel.register("elements", "取样内核", "equip_element", "sample_core");
            MorphWheel.register("elements", "内核爆发", "element_burst", "");
            MorphWheel.register("elements", "切换盈余压缩", "swell_compress", "");
            MorphWheel.register("elements", "终焉净世", "swell_purge", "");
            MorphWheel.register("elements", "解除元素", "equip_element", "clear");
        });
    }
}

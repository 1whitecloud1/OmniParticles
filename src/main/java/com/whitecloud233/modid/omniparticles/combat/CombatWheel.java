package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.client.ui.MorphWheel;
import com.whitecloud233.modid.omniparticles.client.OmniInput;
import com.whitecloud233.modid.omniparticles.client.render.CombatAppearance;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "omniparticles", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CombatWheel {
    private CombatWheel() {}

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        OmniInput.register("special_recall",GLFW.GLFW_KEY_PERIOD,"special_recall");
        OmniInput.register("awaken",GLFW.GLFW_KEY_N,"awaken");
        String[] parts = {"wings", "halo", "claw", "body"};
        int[] keys = {GLFW.GLFW_KEY_U, GLFW.GLFW_KEY_I, GLFW.GLFW_KEY_O, GLFW.GLFW_KEY_Y};
        for (int i=0; i<parts.length; i++) {
            String part=parts[i];
            OmniInput.registerLocal("focus_" + part,keys[i],() -> OmniInput.send("focus_skill",part,
                    com.whitecloud233.modid.omniparticles.network.OmniIntents.Phase.TAP));
        }
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (String id : new String[] { "deconstruct", "cannon", "singularity" })
                MorphWheel.register("combat", "wheel.omniparticles." + id, "combat", id);
            MorphWheel.register("combat", "wheel.omniparticles.disarm", "combat", "off");
            MorphWheel.register("organs","combat.omniparticles.wheel.wings","special","wings");
            MorphWheel.register("organs","combat.omniparticles.wheel.halo","special","halo");
            MorphWheel.register("organs","combat.omniparticles.wheel.claw","special","claw");
            MorphWheel.register("organs","combat.omniparticles.wheel.body","special","body");
            MorphWheel.register("organs","combat.omniparticles.wheel.detach.wings","special","detach:wings");
            MorphWheel.register("organs","combat.omniparticles.wheel.detach.halo","special","detach:halo");
            MorphWheel.register("organs","combat.omniparticles.wheel.detach.claw","special","detach:claw");
            MorphWheel.register("organs","combat.omniparticles.wheel.detach.all","special","clear_organs");
            MorphWheel.register("organs","combat.omniparticles.wheel.recall","special_recall","");
            MorphWheel.register("mobility","wheel.omniparticles.tether","special","tether");
            MorphWheel.register("mobility","wheel.omniparticles.decoy","special","decoy");
            MorphWheel.register("mobility","wheel.omniparticles.camouflage","special","camouflage");
            MorphWheel.register("mobility","combat.omniparticles.wheel.stop","special","body");
            CombatAppearance.install();
        });
    }
}

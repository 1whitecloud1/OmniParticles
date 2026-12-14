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
        OmniInput.register("special_recall",GLFW.GLFW_KEY_N,"special_recall");
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (String id : new String[] { "deconstruct", "cannon", "singularity" })
                MorphWheel.register("combat", "wheel.omniparticles." + id, "combat", id);
            MorphWheel.register("combat", "wheel.omniparticles.disarm", "combat", "off");
            MorphWheel.register("organs","千羽解构翼","special","wings");
            MorphWheel.register("organs","背生神环","special","halo");
            MorphWheel.register("organs","畸变巨爪","special","claw");
            MorphWheel.register("organs","控制切回本体","special","body");
            MorphWheel.register("organs","卸下千羽翼","special","detach:wings");
            MorphWheel.register("organs","卸下神环","special","detach:halo");
            MorphWheel.register("organs","卸下巨爪","special","detach:claw");
            MorphWheel.register("organs","卸下全部外件","special","clear_organs");
            MorphWheel.register("organs","收回护域／羽刃","special_recall","");
            MorphWheel.register("mobility","飞索","special","tether");
            MorphWheel.register("mobility","替身","special","decoy");
            MorphWheel.register("mobility","光学迷彩","special","camouflage");
            MorphWheel.register("mobility","停止当前特技","special","body");
            CombatAppearance.install();
        });
    }
}

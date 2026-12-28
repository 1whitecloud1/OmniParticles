package com.whitecloud233.modid.omniparticles;

import com.whitecloud233.modid.omniparticles.guide.GuideItems;
import com.whitecloud233.modid.omniparticles.coop.RescueTether;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.network.OmniNetwork;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Composition root only: playable rules live with their feature packages. */
@Mod(Omniparticles.MODID)
public final class Omniparticles {
    public static final String MODID = "omniparticles";

    public Omniparticles() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        GuideItems.ITEMS.register(modBus);
        Forms.registerTypes(modBus);
        modBus.addListener(Omniparticles::creativeContents);
        OmniIntents.install();
        com.whitecloud233.modid.omniparticles.study.Studies.install();
        OmniIntents.registerAction("primary", RescueTether::primary);
        OmniNetwork.install();
        Forms.install();
        com.whitecloud233.modid.omniparticles.growth.Growth.install();
        com.whitecloud233.modid.omniparticles.tuning.Tuning.install();
        com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.install();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
    }

    private static void creativeContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(GuideItems.HANDBOOK.get());
        }
    }
}

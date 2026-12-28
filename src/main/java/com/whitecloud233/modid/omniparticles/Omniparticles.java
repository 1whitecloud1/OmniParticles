package com.whitecloud233.modid.omniparticles;

import com.whitecloud233.modid.omniparticles.guide.GuideItems;
import com.whitecloud233.modid.omniparticles.coop.RescueTether;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import com.whitecloud233.modid.omniparticles.network.OmniPayloads;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/** Composition root only: playable rules live with their feature packages. */
@Mod(Omniparticles.MODID)
public final class Omniparticles {
    public static final String MODID = "omniparticles";

    public Omniparticles(IEventBus modBus, ModContainer modContainer) {
        GuideItems.ITEMS.register(modBus);
        Forms.registerTypes(modBus);
        modBus.addListener(Omniparticles::creativeContents);
        OmniIntents.install();
        com.whitecloud233.modid.omniparticles.study.Studies.install();
        OmniIntents.registerAction("primary", RescueTether::primary);
        OmniPayloads.register(modBus);
        Forms.install();
        com.whitecloud233.modid.omniparticles.growth.Growth.install();
        modContainer.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
    }

    private static void creativeContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(GuideItems.HANDBOOK.get());
        }
    }
}

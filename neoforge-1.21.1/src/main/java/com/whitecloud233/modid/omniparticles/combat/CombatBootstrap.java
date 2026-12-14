package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@net.neoforged.fml.common.EventBusSubscriber(modid = "omniparticles")
public final class CombatBootstrap {
    private CombatBootstrap() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            OmniIntents.register("combat", CombatHooks::select);
            OmniIntents.register("loadout", DiscreteLoadout::apply);
            OmniIntents.register("focus_skill", SpecialSkills::focusWorn);
            OmniIntents.registerAction("primary", (p, a, phase) -> SpecialSkills.action(p,0,phase)
                    || SpecialSkills.mainAllowed(p) && CombatHooks.action(p,0,phase));
            OmniIntents.registerAction("secondary", (p, a, phase) -> SpecialSkills.action(p,1,phase)
                    || SpecialSkills.mainAllowed(p) && CombatHooks.action(p,1,phase));
            MorphSessions.listen(CombatHooks::changed);
            SpecialSkills.install();
            OmniIntents.register("disguise_whiff",Mobility::missedSwing);
            PointTransfer.install();
        });
    }
}

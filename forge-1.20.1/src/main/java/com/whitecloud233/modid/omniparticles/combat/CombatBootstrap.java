package com.whitecloud233.modid.omniparticles.combat;

import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.network.OmniIntents;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid = "omniparticles", bus = Mod.EventBusSubscriber.Bus.MOD)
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
            ScoutWire.install();
            DisguiseWire.install();
            OmniIntents.register("disguise_whiff",Mobility::missedSwing);
            MobParticleScene.install();
            TransitWire.install();PointTransfer.install();
        });
    }
}

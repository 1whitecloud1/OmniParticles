package com.whitecloud233.modid.omniparticles.network;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import com.whitecloud233.modid.omniparticles.combat.CombatLook;
import com.whitecloud233.modid.omniparticles.combat.DisguiseWire;
import com.whitecloud233.modid.omniparticles.combat.HudSync;
import com.whitecloud233.modid.omniparticles.combat.MobParticleScene;
import com.whitecloud233.modid.omniparticles.combat.ScoutWire;
import com.whitecloud233.modid.omniparticles.combat.TransitWire;
import com.whitecloud233.modid.omniparticles.elements.ElementPackets;
import com.whitecloud233.modid.omniparticles.forms.GrowthWire;
import com.whitecloud233.modid.omniparticles.forms.PuddleWire;
import com.whitecloud233.modid.omniparticles.forms.SqueezeTripWire;
import com.whitecloud233.modid.omniparticles.mimic.MimicSync;
import com.whitecloud233.modid.omniparticles.render.bedrock.BedrockFxWire;
import com.whitecloud233.modid.omniparticles.settings.SettingsWire;
import com.whitecloud233.modid.omniparticles.visual.EyeCues;

/** Composition root for play payloads. Gameplay and codecs remain in their owning features. */
public final class OmniPayloads {
    private OmniPayloads() {}

    public static void register(IEventBus bus) {
        bus.addListener(OmniPayloads::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        CombatLook.register(registrar);
        DisguiseWire.register(registrar);
        HudSync.register(registrar);
        MobParticleScene.register(registrar);
        ScoutWire.register(registrar);
        TransitWire.register(registrar);
        ElementPackets.register(registrar);
        GrowthWire.register(registrar);
        PuddleWire.register(registrar);
        SqueezeTripWire.register(registrar);
        MimicSync.register(registrar);
        OmniNetwork.register(registrar);
        WheelPinWire.register(registrar);
        BedrockFxWire.register(registrar);
        SettingsWire.register(registrar);
        EyeCues.register(registrar);
        com.whitecloud233.modid.omniparticles.awakening.AwakeningFx.register(registrar);
        com.whitecloud233.modid.omniparticles.study.StudyWire.register(registrar);
        com.whitecloud233.modid.omniparticles.tuning.TuningWire.register(registrar);
    }
}

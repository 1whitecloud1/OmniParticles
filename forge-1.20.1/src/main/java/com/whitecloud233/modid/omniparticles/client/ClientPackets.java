package com.whitecloud233.modid.omniparticles.client;

import com.whitecloud233.modid.omniparticles.client.ui.GuideScreen;
import com.whitecloud233.modid.omniparticles.body.RemainsCue;
import com.whitecloud233.modid.omniparticles.client.render.BodyRemains;
import com.whitecloud233.modid.omniparticles.network.OmniNetwork;
import net.minecraft.client.Minecraft;

/** Client packet entry points isolated from the dedicated server loader. */
public final class ClientPackets {
    private ClientPackets() {}

    public static void state(OmniNetwork.State state) {
        ClientMorphs.accept(state);
    }

    public static void remains(RemainsCue cue) {
        BodyRemains.accept(cue);
    }

    public static void guide() {
        Minecraft.getInstance().setScreen(new GuideScreen());
    }
}

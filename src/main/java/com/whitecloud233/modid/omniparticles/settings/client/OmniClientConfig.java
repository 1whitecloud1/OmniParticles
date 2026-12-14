package com.whitecloud233.modid.omniparticles.settings.client;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Physical-client registration only; room rules and persistence live on the server. */
@Mod(value=Omniparticles.MODID,dist=Dist.CLIENT)
public final class OmniClientConfig {
    public OmniClientConfig(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,(ignored,parent)->new ForgeModSettings(parent));
    }
}

package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.combat.HudSync;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="omniparticles",value=Dist.CLIENT)
public final class HudStatus {
    private static HudSync.Snapshot last;
    public static void accept(HudSync.Snapshot value){last=value;}
    public static HudSync.State client(){var p=Minecraft.getInstance().player;return p!=null&&last!=null&&last.actor()==p.getId()&&p.level().dimension().location().equals(last.dimension())?last.view():HudSync.State.EMPTY;}
    @SubscribeEvent public static void clear(ClientPlayerNetworkEvent.LoggingOut e){last=null;}
    private HudStatus(){}
}
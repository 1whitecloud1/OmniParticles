package com.whitecloud233.modid.omniparticles.elements;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "omniparticles")
public final class ElementAudience {
    private ElementAudience() {}

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ElementPackets.initial(player, player);
    }
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ElementPackets.changed(player);
    }
    @SubscribeEvent
    public static void arrive(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ElementPackets.changed(player);
    }
    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer subject
                && !observer.hasDisconnected() && observer.level()==subject.level()) {
            ElementPackets.initial(observer, subject);
        }
    }
    @SubscribeEvent
    public static void untrack(PlayerEvent.StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer subject
                && observer!=subject && !observer.hasDisconnected()) {
            ElementPackets.stopped(observer, subject);
        }
    }
}

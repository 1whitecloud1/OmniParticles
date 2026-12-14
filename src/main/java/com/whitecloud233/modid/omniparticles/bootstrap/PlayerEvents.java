package com.whitecloud233.modid.omniparticles.bootstrap;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.form.MorphSessions;
import com.whitecloud233.modid.omniparticles.body.DeathBodies;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.guide.GuideGrant;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

/** The only platform adapter for the P1 session and grant events. */
@net.neoforged.fml.common.EventBusSubscriber(modid = Omniparticles.MODID)
public final class PlayerEvents {
    private PlayerEvents() {}

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MorphSessions.joined(player);
            GuideGrant.joined(player);
            DeathBodies.observeNearby(player);
        }
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer watcher) {
            MorphSessions.tracking(watcher, event.getTarget());
            if (event.getTarget() instanceof ServerPlayer owner) DeathBodies.observe(watcher,owner);
        }
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MorphSessions.disconnected(player);
            GuideGrant.left(player);
            DeathBodies.clear(player);
        }
    }

    @SubscribeEvent
    public static void arrive(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MorphSessions.arrived(player);
            DeathBodies.observeNearby(player);
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!event.isEndConquered()) DeathBodies.respawn(player);
            MorphSessions.arrived(player);
        }
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player) {
            MorphRecord.died(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void die(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var before = MorphSessions.current(player);
            DeathBodies.capture(player, new com.whitecloud233.modid.omniparticles.form.MorphState(
                    before.form(), Forms.effectiveScale(player,before), before.style(), before.since()), event.getSource());
            MorphSessions.died(player);
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MorphSessions.tick(player);
            GuideGrant.tick(player);
            if(player.tickCount%10==0) DeathBodies.observeNearby(player);
        }
    }
}

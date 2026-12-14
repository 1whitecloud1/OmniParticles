package com.whitecloud233.modid.omniparticles.client;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.network.DimensionSnapshotBuffer;
import com.whitecloud233.modid.omniparticles.network.OmniNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Applied snapshots are keyed by player identity, entity lifetime and dimension. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class ClientMorphs {
    private static final Map<UUID, Slot> STATE = new HashMap<>();
    private static final int SNAPSHOT_TTL_TICKS = 80;
    private static final DimensionSnapshotBuffer<ResourceLocation, OmniNetwork.State> PENDING =
            new DimensionSnapshotBuffer<>(128, SNAPSHOT_TTL_TICKS);
    private static ClientLevel currentLevel;
    private static long clock;

    private ClientMorphs() {}

    public static MorphState current(Player actor) {
        Slot slot = STATE.get(actor.getUUID());
        if (slot == null || slot.applied != actor || actor.level() != currentLevel || slot.message.entity() != actor.getId()
                || !slot.message.dimension().equals(actor.level().dimension().location())) {
            return MorphState.DEFAULT;
        }
        return slot.message.value();
    }

    public static void accept(OmniNetwork.State msg) {
        ClientLevel level = Minecraft.getInstance().level;
        observeLevel(level);
        if(level==null||!msg.dimension().equals(level.dimension().location())) {
            PENDING.offer(msg.owner(), msg.dimension(), msg.entity(), msg.revision(), clock, msg);
            return;
        }
        acceptCurrent(level,msg);
    }

    private static void acceptCurrent(ClientLevel level,OmniNetwork.State msg) {
        Slot old = STATE.get(msg.owner());
        if (old != null && old.applied != null && !belongsTo(level, old, old.applied)) old = null;
        if (old != null && old.message.entity() == msg.entity() && old.message.dimension().equals(msg.dimension())
                && old.message.revision() >= msg.revision()) {
            return;
        }
        var previous=old!=null && old.applied!=null && old.message.entity()==msg.entity()
                && old.message.dimension().equals(msg.dimension()) ? old.message.value():null;
        Slot slot = new Slot(msg, clock, previous);
        STATE.put(msg.owner(), slot);
        apply(level, slot);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        clock++;
        PENDING.expire(clock);
        ClientLevel level = Minecraft.getInstance().level;
        observeLevel(level);
        if (level == null) {
            return;
        }
        STATE.values().removeIf(slot -> {
            if (slot.applied != null && !belongsTo(level, slot, slot.applied)) return true;
            if (apply(level, slot)) {
                slot.lastSeen = clock;
                return false;
            }
            return clock - slot.lastSeen > SNAPSHOT_TTL_TICKS;
        });
    }

    /** Re-tracking the same server ID creates a new client entity, with no inherited pose. */
    @SubscribeEvent
    public static void untrack(EntityLeaveLevelEvent event) {
        if (event.getLevel() != currentLevel || !(event.getEntity() instanceof Player player)) return;
        STATE.computeIfPresent(player.getUUID(), (id, slot) -> slot.applied == player ? null : slot);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        STATE.clear();PENDING.clear();
        currentLevel = null;
        clock = 0L;
    }

    private static void observeLevel(ClientLevel level) {
        if (level != currentLevel) {
            currentLevel = level;
            // Keep packets for a just-created dimension until its player entity is attached.
            if (level != null) {
                STATE.values().removeIf(slot -> !slot.message.dimension().equals(level.dimension().location())
                        || slot.applied != null && slot.applied.level() != level);
                PENDING.drain(level.dimension().location(), clock, msg -> acceptCurrent(level, msg));
            }
        }
    }

    private static boolean belongsTo(ClientLevel level, Slot slot, Entity entity) {
        return level != null && entity.level() == level && level.getEntity(slot.message.entity()) == entity;
    }

    private static boolean apply(ClientLevel level, Slot slot) {
        if (level == null || !slot.message.dimension().equals(level.dimension().location())) {
            return false;
        }
        Entity entity = level.getEntity(slot.message.entity());
        if (!(entity instanceof Player p) || !p.getUUID().equals(slot.message.owner())) {
            return false;
        }
        if (entity != slot.applied) {
            slot.applied = entity;
            p.refreshDimensions();
            if(p instanceof net.minecraft.client.player.AbstractClientPlayer actor)
                com.whitecloud233.modid.omniparticles.client.render.BodyCoatRenderer.observe(actor,slot.previous,slot.message.value());
            if (Boolean.getBoolean("omniparticles.qa") && p == Minecraft.getInstance().player) {
                LogUtils.getLogger().info("OMNI_QA_STATE form={} scale={} style={} revision={}",
                        slot.message.value().form(), slot.message.value().scale(), slot.message.value().style(),
                        slot.message.revision());
            }
        }
        return true;
    }

    private static final class Slot {
        final OmniNetwork.State message;
        final MorphState previous;
        long lastSeen;
        Entity applied;

        Slot(OmniNetwork.State message, long now, MorphState previous) {
            this.previous=previous;
            this.message = message;
            lastSeen = now;
        }
    }
}
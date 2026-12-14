package com.whitecloud233.modid.omniparticles.forms.client;

import com.whitecloud233.modid.omniparticles.Omniparticles;
import com.whitecloud233.modid.omniparticles.client.ClientMorphs;
import com.whitecloud233.modid.omniparticles.form.MorphState;
import com.whitecloud233.modid.omniparticles.forms.Forms;
import com.whitecloud233.modid.omniparticles.forms.GrowthWire;
import com.whitecloud233.modid.omniparticles.network.DimensionSnapshotBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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

/** Admits scale only after matching the tracked actor, dimension and installed base pose. */
@Mod.EventBusSubscriber(modid = Omniparticles.MODID, value = Dist.CLIENT)
public final class ClientGrowth {
    private static final Map<UUID, Entry> FIT = new HashMap<>();
    private static final int SNAPSHOT_TTL_TICKS = 100;
    private static final DimensionSnapshotBuffer<ResourceLocation, GrowthWire.Actual> PENDING =
            new DimensionSnapshotBuffer<>(128, SNAPSHOT_TTL_TICKS);
    private static ClientLevel world;
    private static long tick;

    private ClientGrowth() {}

    static double actual(Player player, MorphState state) {
        Entry old = FIT.get(player.getUUID());
        return old != null && old.actor == player && player.level() == world && matches(old.msg, player, state) ? old.msg.scale() : 1f;
    }

    static boolean compressed(Player player, MorphState state) {
        Entry old = FIT.get(player.getUUID());
        return old != null && old.actor == player && player.level() == world && matches(old.msg, player, state) && old.msg.compressed();
    }

    private static boolean matches(GrowthWire.Actual actual, Player player, MorphState pose) {
        return actual.entityId() == player.getId() && actual.dimension().equals(player.level().dimension().location())
                && actual.shape().equals(Forms.growthShape(pose));
    }

    public static void accept(GrowthWire.Actual message) {
        observeLevel(Minecraft.getInstance().level);
        if(world==null||!message.dimension().equals(world.dimension().location())) {
            PENDING.offer(message.uuid(), message.dimension(), message.entityId(), message.revision(), tick, message);
            return;
        }
        acceptCurrent(message);
    }

    private static void acceptCurrent(GrowthWire.Actual message) {
        Entry prior = FIT.get(message.uuid());
        if (prior != null && (prior.actor == null || belongs(prior)) && prior.msg.entityId() == message.entityId()
                && prior.msg.dimension().equals(message.dimension()) && prior.msg.revision() >= message.revision()) return;
        Entry now = new Entry(message);
        FIT.put(message.uuid(), now);
        update(now);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        PENDING.expire(tick);
        observeLevel(Minecraft.getInstance().level);
        FIT.values().removeIf(value -> value.actor != null && !belongs(value)
                || !update(value) && tick - value.seen > SNAPSHOT_TTL_TICKS);
    }

    @SubscribeEvent
    public static void untrack(EntityLeaveLevelEvent event) {
        if (event.getLevel() != world || !(event.getEntity() instanceof Player player)) return;
        FIT.computeIfPresent(player.getUUID(), (id, entry) -> entry.actor == player ? null : entry);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        world = null;
        tick = 0;
        FIT.clear();PENDING.clear();
    }

    private static void observeLevel(ClientLevel level) {
        if (level == world) return;
        world = level;
        if(world==null)return;
        FIT.values().removeIf(value -> !value.msg.dimension().equals(world.dimension().location())
                || value.actor != null && value.actor.level() != world);
        PENDING.drain(level.dimension().location(), tick, ClientGrowth::acceptCurrent);
    }

    private static boolean belongs(Entry value) {
        return world != null && value.actor.level() == world && world.getEntity(value.msg.entityId()) == value.actor;
    }

    private static boolean update(Entry slot) {
        if (world == null) return false;
        Entity entity = world.getEntity(slot.msg.entityId());
        if (!(entity instanceof Player player) || !player.getUUID().equals(slot.msg.uuid())) return false;
        slot.seen = tick;
        String key = Forms.growthShape(ClientMorphs.current(player));
        if (slot.actor != player || !key.equals(slot.shape)) {
            slot.actor = player;
            slot.shape = key;
            player.refreshDimensions();
        }
        return true;
    }

    private static final class Entry {
        final GrowthWire.Actual msg;
        long seen = tick;
        Entity actor;
        String shape = "";
        Entry(GrowthWire.Actual msg) { this.msg = msg; }
    }
}

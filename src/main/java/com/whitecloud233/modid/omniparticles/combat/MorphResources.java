package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-thread accounts: persistent mass and temporary disjoint particle leases.
 * Neither has any relation to the separate surplus/swell account. */
public final class MorphResources {
    private static final String MASS = "omniparticles:mass";
    private static final int GRAINS = GrainPool.CAPACITY;
    private static final Map<UUID, GrainPool> POOLS = new HashMap<>();

    private MorphResources() {}

    public static int mass(ServerPlayer player) {
        var tag = PlayerRecords.read(player);
        return tag.contains(MASS, Tag.TAG_INT) ? Math.max(0, Math.min(100, tag.getInt(MASS))) : 100;
    }

    public static boolean spend(ServerPlayer player, int amount) {
        if (amount < 0 || amount > 100) return false;
        if (player.isCreative() || amount == 0) return true;
        int current = mass(player);
        if (current < amount) return false;
        PlayerRecords.edit(player).putInt(MASS, current - amount);
        return true;
    }

    public static void refund(ServerPlayer player, int amount) {
        if (player.isCreative() || amount <= 0) return;
        int current = mass(player);
        if (current < 100) PlayerRecords.edit(player).putInt(MASS, current + Math.min(100 - current, amount));
    }

    public static boolean borrow(ServerPlayer player, String owner, int count) {
        return borrow(player, owner, count, null);
    }

    static boolean borrow(ServerPlayer player, String owner, int count, int[] preference) {
        if (owner == null || owner.isEmpty() || count < 1 || count > GRAINS) return false;
        return pool(player).take(owner, count, preference);
    }

    static int borrowRegion(ServerPlayer player, String owner, int[] region, int limit) {
        return pool(player).takeRegion(owner, region, limit);
    }

    static void attach(ServerPlayer player, String organ) { pool(player).attach(organ, GrainRegions.socket(organ)); }
    static void detach(ServerPlayer player, String organ) {
        GrainPool pool = POOLS.get(player.getUUID());
        if (pool != null) pool.detach(organ);
    }
    static int socketCells(ServerPlayer player, String organ) {
        GrainPool pool = POOLS.get(player.getUUID());
        return pool == null ? 0 : pool.socketCells(organ);
    }
    static BitSet hidden(ServerPlayer player) {
        GrainPool pool = POOLS.get(player.getUUID());
        return pool == null ? new BitSet() : pool.hidden();
    }
    static BitSet coreMask(ServerPlayer player) {
        var pool=POOLS.get(player.getUUID());
        return pool==null ? new BitSet() : pool.occupiedDuring(Singularity.LEASE);
    }
    static GrainPool.WoundDelta wounds(ServerPlayer player, int count, int[] ordered) {
        return pool(player).wounds(count, ordered);
    }
    private static GrainPool pool(ServerPlayer player) {
        return POOLS.computeIfAbsent(player.getUUID(), id -> new GrainPool());
    }

    public static void release(ServerPlayer player, String owner) {
        GrainPool pool = POOLS.get(player.getUUID());
        if (pool == null) return;
        pool.release(owner);
        if (pool.empty()) POOLS.remove(player.getUUID());
    }

    public static int available(ServerPlayer player) {
        GrainPool pool = POOLS.get(player.getUUID());
        return pool == null ? GRAINS : pool.available();
    }

    static void clear(ServerPlayer player) { POOLS.remove(player.getUUID()); }
    static void clearAll() { POOLS.clear(); }

}

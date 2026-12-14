package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;

import java.util.HashMap;
import java.util.Map;

/** A live deadline survives a slow tick; a wall deadline survives save/quit. */
final class CombatCooldowns {
    private static final String KEY = "omniparticles:combat";
    private final Map<String, Long> ticks = new HashMap<>();

    static CompoundTag stored(ServerPlayer owner) {
        CompoundTag data = PlayerRecords.edit(owner);
        if (!data.contains(KEY, CompoundTag.TAG_COMPOUND)) data.put(KEY, new CompoundTag());
        return data.getCompound(KEY);
    }

    boolean ready(ServerPlayer owner, String action) {
        long remaining = remainingMs(owner, action);
        if (remaining <= 0) return true;
        notice(owner, "特技仍在冷却：" + (remaining + 999) / 1000 + " 秒");
        return false;
    }

    private long remainingMs(ServerPlayer owner, String action) {
        long tickRemaining = ticks.getOrDefault(action, 0L) - owner.serverLevel().getGameTime();
        long msRemaining = stored(owner).getLong(action) - System.currentTimeMillis();
        return Math.max(tickRemaining * 50, msRemaining);
    }

    int remainingTicks(ServerPlayer p,String key) {
        if(key.isEmpty())return 0;
        return (int)Math.min(72000, Math.max(0,(remainingMs(p,key)+49)/50));
    }

    boolean cooling(ServerPlayer owner, String action) { return remainingMs(owner, action) > 0; }

    void start(ServerPlayer owner, String action, int seconds) {
        startTicks(owner, action, seconds * 20);
    }

    void startTicks(ServerPlayer owner, String action, int duration) {
        stored(owner).putLong(action, System.currentTimeMillis() + duration * 50L);
        ticks.put(action, owner.serverLevel().getGameTime() + duration);
    }

    boolean refund(ServerPlayer owner, String action, int duration) {
        if (duration <= 0 || action.isEmpty() || !cooling(owner, action)) return false;
        var saved = stored(owner);
        saved.putLong(action, Math.max(System.currentTimeMillis(), saved.getLong(action) - duration * 50L));
        long now = owner.serverLevel().getGameTime();
        ticks.computeIfPresent(action, (k, until) -> Math.max(now, until - duration));
        return true;
    }

    static void notice(ServerPlayer owner, String text) {
        owner.displayClientMessage(Component.literal(text), true);
    }
}

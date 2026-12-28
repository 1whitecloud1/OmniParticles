package com.whitecloud233.modid.omniparticles.combat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.tuning.Tuning;
import com.whitecloud233.modid.omniparticles.tuning.TuningSnapshot.Timing;

import java.util.HashMap;
import java.util.Map;

/** One player's live deadlines survive slow ticks; wall deadlines survive save/quit. */
public final class CombatCooldowns {
    private static final String KEY = "omniparticles:combat";
    private final Map<String, Long> ticks = new HashMap<>();

    static CompoundTag stored(ServerPlayer owner) {
        CompoundTag data = PlayerRecords.edit(owner);
        if (!data.contains(KEY, CompoundTag.TAG_COMPOUND)) data.put(KEY, new CompoundTag());
        return data.getCompound(KEY);
    }

    boolean ready(ServerPlayer owner, String action) {
        if (!Tuning.require(owner, action)) return false;
        long remaining = remainingMs(owner, action);
        if (remaining <= 0) return true;
        notice(owner, "combat.omniparticles.cooldown", (remaining + 999) / 1000);
        return false;
    }

    private static String deadline(String action) {
        return switch (action) {
            case "scout.recall", "scout.transfer" -> "scout";
            case "toggle_mode" -> "halo_mode";
            default -> action;
        };
    }

    private long remainingMs(ServerPlayer owner, String action) {
        action = deadline(action);
        long tickRemaining = ticks.getOrDefault(action, 0L) - owner.serverLevel().getGameTime();
        long msRemaining = stored(owner).getLong(action) - System.currentTimeMillis();
        return Math.max(tickRemaining * 50, msRemaining);
    }

    public int remainingTicks(ServerPlayer p,String key) {
        if(key.isEmpty())return 0;
        return (int)Math.min(72000, Math.max(0,(remainingMs(p,key)+49)/50));
    }

    public int totalTicks(ServerPlayer owner, String action, int baseTicks) {
        if (action.isEmpty()) return 0;
        if (remainingMs(owner, action) > 0) {
            int active = stored(owner).getInt(deadline(action) + ".total");
            return active > 0 ? active : baseTicks; // pre-tuning deadlines have no metadata
        }
        return Math.max(0, Tuning.ticks(owner, action, baseTicks));
    }

    boolean cooling(ServerPlayer owner, String action) {
        return !Tuning.enabled(owner, action) || remainingMs(owner, action) > 0;
    }

    void start(ServerPlayer owner, String action, int seconds) {
        startTicks(owner, action, seconds * 20);
    }

    public void startTicks(ServerPlayer owner, String action, int duration) {
        startResolved(owner, action, Tuning.timing(owner, action, duration));
    }

    /** Freeze both size and refund policy with the deadline, including across a relog. */
    void startResolved(ServerPlayer owner, String action, Timing timing) {
        if (timing.ticks() <= 0) return;
        String key = deadline(action);
        var saved = stored(owner);
        saved.putLong(key, System.currentTimeMillis() + timing.ticks() * 50L);
        saved.putInt(key + ".total", timing.ticks());
        saved.putBoolean(key + ".fixed", timing.fixed());
        ticks.put(key, owner.serverLevel().getGameTime() + timing.ticks());
    }

    boolean refund(ServerPlayer owner, String action, int duration) {
        if (duration <= 0 || action.isEmpty() || remainingMs(owner, action) <= 0) return false;
        action = deadline(action);
        var saved = stored(owner);
        if (saved.getBoolean(action + ".fixed")) return false;
        saved.putLong(action, Math.max(System.currentTimeMillis(), saved.getLong(action) - duration * 50L));
        long now = owner.serverLevel().getGameTime();
        ticks.computeIfPresent(action, (k, until) -> Math.max(now, until - duration));
        return true;
    }

    static void notice(ServerPlayer owner, String key, Object... args) {
        owner.displayClientMessage(Component.translatable(key, args), true);
    }
}

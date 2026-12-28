package com.whitecloud233.modid.omniparticles.tuning;

import com.whitecloud233.modid.omniparticles.elements.CrossFormChain;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Server-side entry point. A cast may keep its immutable snapshot after a settings change. */
public final class Tuning {
    private Tuning() {}

    public static void install() { TuningWire.install(); }

    public static TuningSnapshot snapshot(ServerPlayer player) {
        return TuningData.of(player).snapshot(player);
    }

    public static double number(ServerPlayer player, String key) {
        return snapshot(player).number(TuningField.byId(key));
    }

    public static TuningSnapshot.Timing timing(ServerPlayer player, String key, int baseTicks) {
        return snapshot(player).timing(key, baseTicks, CrossFormChain.cooldownFactor(player));
    }

    /** -1 rejects a new cast. Zero permits it without starting any timer. */
    public static int ticks(ServerPlayer player, String key, int baseTicks) {
        return timing(player, key, baseTicks).ticks();
    }

    public static boolean enabled(ServerPlayer player, String key) { return snapshot(player).enabled(key); }

    public static boolean require(ServerPlayer player, String key) {
        if (enabled(player, key)) return true;
        var label = Component.translatable(TuningField.action(key, 0).label());
        player.displayClientMessage(Component.translatable("tuning.omniparticles.disabled", label), true);
        return false;
    }
}

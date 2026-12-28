package com.whitecloud233.modid.omniparticles.awakening;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Stage is frozen before paying for the cast. Only confirmed hits debit a player's allowance. */
final class StrikeBudget {
    private static final float PLAYER_LIMIT = 16;
    private final float factor;
    private final Map<UUID, Float> paid = new HashMap<>();
    private final Set<UUID> controlled = new HashSet<>();

    StrikeBudget(int stage) { factor = 1 + .08f * Math.min(4, Math.max(0, stage)); }

    float amount(UUID player, float base) {
        return limit(player, base * factor);
    }

    float limit(UUID player, float amount) {
        if (!Float.isFinite(amount) || amount <= 0) return 0;
        return player == null ? amount : Math.max(0, Math.min(amount, PLAYER_LIMIT - paid.getOrDefault(player, 0f)));
    }

    void confirm(UUID player, float amount) {
        if (player != null && amount > 0) paid.merge(player, limit(player, amount), Float::sum);
    }

    float reaction(UUID player, float amount) {
        float allowed = limit(player, amount);
        confirm(player, allowed);
        return allowed;
    }

    boolean control(UUID player) { return player == null || controlled.add(player); }
}

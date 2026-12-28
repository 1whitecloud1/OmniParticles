package com.whitecloud233.modid.omniparticles.awakening;

import com.whitecloud233.modid.omniparticles.settings.PlayerRelations;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A cast-local pool, separate from gold hearts and other mods' absorption. */
final class Ward {
    private final ServerPlayer owner;
    private final ServerLevel world;
    private final float capacity;
    private final Map<UUID, Float> left = new HashMap<>();
    private long until;

    Ward(ServerPlayer owner, float capacity) {
        this.owner = owner;
        this.world = owner.serverLevel();
        this.capacity = capacity;
        fill(owner, capacity);
    }

    void fill(ServerPlayer actor, float amount) {
        UUID id = actor.getUUID();
        left.put(id, Math.min(capacity, left.getOrDefault(id, capacity) + amount));
    }

    float absorb(ServerPlayer actor, float damage) {
        UUID id = actor.getUUID();
        float hp = left.getOrDefault(id, 0f);
        if (hp <= 0 || damage <= 0 || actor.level() != world || !PlayerRelations.friendly(owner, actor)) return damage;
        float used = Math.min(hp, damage);
        left.put(id, hp - used);
        return damage - used;
    }

    void refresh(long deadline) {
        left.clear();
        until = deadline;
    }

    void forget(ServerPlayer p) { left.remove(p.getUUID()); }
    boolean lingering() {
        return until > world.getGameTime() && owner.level() == world && owner.isAlive()
                && !owner.isRemoved() && !owner.isSpectator();
    }
}

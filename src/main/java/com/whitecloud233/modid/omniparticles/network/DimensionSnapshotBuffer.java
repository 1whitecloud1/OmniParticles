package com.whitecloud233.modid.omniparticles.network;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Buffers snapshots for worlds not yet attached. Call only on the owning client thread. */
public final class DimensionSnapshotBuffer<D, M> {
    private record Key<D>(UUID owner, D dimension) {}
    private record Entry<M>(int entity, long revision, long receivedAt, M message) {}

    private final int capacity;
    private final int ttlTicks;
    private final Map<Key<D>, Entry<M>> pending = new LinkedHashMap<>();

    public DimensionSnapshotBuffer(int capacity, int ttlTicks) {
        if (capacity < 1 || ttlTicks < 0) throw new IllegalArgumentException("Invalid snapshot buffer bounds");
        this.capacity = capacity;
        this.ttlTicks = ttlTicks;
    }

    public void offer(UUID owner, D dimension, int entity, long revision, long now, M message) {
        var key = new Key<>(owner, dimension);
        var previous = pending.get(key);
        if (previous != null && previous.entity() == entity && previous.revision() >= revision) return;
        if (previous == null && pending.size() >= capacity) pending.remove(pending.keySet().iterator().next());
        pending.put(key, new Entry<>(entity, revision, now, message));
    }

    public void expire(long now) {
        pending.values().removeIf(entry -> now - entry.receivedAt() > ttlTicks);
    }

    public void drain(D dimension, long now, Consumer<? super M> accept) {
        var iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            var next = iterator.next();
            if (!next.getKey().dimension().equals(dimension)) continue;
            var value = next.getValue();
            iterator.remove();
            if (now - value.receivedAt() <= ttlTicks) accept.accept(value.message());
        }
    }

    public void clear() {
        pending.clear();
    }
}

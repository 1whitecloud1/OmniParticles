package com.whitecloud233.modid.omniparticles.combat;

import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Shared actor-slot limit; visibility and actor validation belong to the client. */
public final class MobParticleBudget {
    public static final int LIMIT = 10;

    private MobParticleBudget() {}

    public static <K, R> void refill(Map<K, R> slots, Iterable<R> candidates,
                                    Function<R, K> key, Predicate<R> eligible) {
        slots.clear();
        for (R candidate : candidates) {
            if (slots.size() >= LIMIT) break;
            if (eligible.test(candidate)) slots.put(key.apply(candidate), candidate);
        }
    }
}

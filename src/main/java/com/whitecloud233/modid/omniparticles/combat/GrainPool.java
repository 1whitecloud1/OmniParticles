package com.whitecloud233.modid.omniparticles.combat;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

/** Disjoint numbered body loans. Organ sockets loan only healthy, unclaimed
 * body grains to their own renderer; real wounds can pre-empt those sockets. */
final class GrainPool {
    static final int CAPACITY = 1728;
    static final String INJURY = "combat:wounds";
    private final BitSet occupied = new BitSet(CAPACITY);
    private final BitSet sockets = new BitSet(CAPACITY);
    private final Map<String, BitSet> loans = new HashMap<>();
    private final Map<String, BitSet> worn = new HashMap<>();

    int available() { return CAPACITY - hidden().cardinality(); }
    boolean empty() { return loans.isEmpty() && worn.isEmpty(); }

    BitSet hidden() {
        var result = (BitSet) occupied.clone();
        result.or(sockets);
        return result;
    }

    /** Occupied authoritative cells, not healthy worn sockets, while this named effect is live. */
    BitSet occupiedDuring(String lease) {
        return loans.containsKey(lease) ? (BitSet) occupied.clone() : new BitSet();
    }

    void attach(String organ, BitSet region) {
        if (worn.putIfAbsent(organ, (BitSet) region.clone()) == null) sockets.or(region);
    }

    void detach(String organ) {
        if (worn.remove(organ) == null) return;
        sockets.clear();
        worn.values().forEach(sockets::or);
    }

    int socketCells(String organ) {
        var region = worn.get(organ);
        if (region == null) return 0;
        var remainder = (BitSet) region.clone();
        remainder.andNot(occupied);
        return remainder.cardinality();
    }

    boolean take(String owner, int count) { return take(owner, count, null); }

    boolean take(String owner, int count, int[] preference) {
        if (owner == null || owner.isEmpty() || INJURY.equals(owner) || count <= 0 || count > CAPACITY) return false;
        BitSet prior = loans.get(owner);
        if (prior != null) return prior.cardinality() == count;
        var used = hidden();
        if (CAPACITY - used.cardinality() < count) return false;
        var chosen = choose(used, count, preference);
        occupied.or(chosen);
        loans.put(owner, chosen);
        return true;
    }

    int takeRegion(String owner, int[] exact, int limit) {
        if (owner == null || owner.isEmpty() || INJURY.equals(owner) || exact == null || limit <= 0) return 0;
        BitSet prior = loans.get(owner);
        if (prior != null) return prior.cardinality();
        BitSet used = hidden(), selected = new BitSet();
        for (int id : exact) {
            if (id < 0 || id >= CAPACITY || selected.get(id) || used.get(id)) continue;
            selected.set(id);
            if (--limit == 0) break;
        }
        if (!selected.isEmpty()) {
            loans.put(owner,selected);
            occupied.or(selected);
        }
        return selected.cardinality();
    }

    private static BitSet choose(BitSet used, int count, int[] preference) {
        var chosen = new BitSet(CAPACITY);
        if (preference != null) for (int id : preference) {
            if (id >= 0 && id < CAPACITY && !used.get(id) && !chosen.get(id)) {
                chosen.set(id);
                if (--count == 0) return chosen;
            }
        }
        for (int i = used.nextClearBit(0); count > 0 && i < CAPACITY; i = used.nextClearBit(i + 1)) {
            if (chosen.get(i)) continue;
            chosen.set(i);
            --count;
        }
        return chosen;
    }

    record WoundDelta(BitSet lost, BitSet restored) {}

    WoundDelta wounds(int target, int[] ordered) {
        BitSet old = loans.get(INJURY);
        int delta = target - (old == null ? 0 : old.cardinality());
        var lost = new BitSet();
        var restored = new BitSet();
        if (delta > 0) {
            lost = choose(occupied, delta, ordered);
            if (!lost.isEmpty()) {
                loans.computeIfAbsent(INJURY, key -> new BitSet()).or(lost);
                occupied.or(lost);
            }
        } else if (delta < 0) {
            for (int id = old.nextSetBit(0); id >= 0 && delta < 0; id = old.nextSetBit(id + 1), ++delta)
                restored.set(id);
            old.andNot(restored);
            occupied.andNot(restored);
            if (old.isEmpty()) loans.remove(INJURY);
        }
        return new WoundDelta(lost, restored);
    }

    void release(String owner) {
        BitSet ids = loans.remove(owner);
        if (ids != null) occupied.andNot(ids);
    }
}

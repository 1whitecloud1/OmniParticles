package com.whitecloud233.modid.omniparticles.elements;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Per-target logical state. All deadlines use a 60 Hz unit, not a render clock. */
public final class AuraLedger {
    private static final int SEED = 150 * 2, REPLACEMENT = 75 * 2, ICD = 20 * 2;
    private final List<Slot> slots = new ArrayList<>(2);
    private long lock;
    private long contactTime = -1;
    private UUID contactOwner;
    private Element contactElement;
    private long lastMarked;

    private record Slot(Element element, UUID owner, long expiry) {}
    public record Trigger(Reaction reaction, float strength) {}
    /** Read-only reticle data. Deadlines use the same 60 Hz units as contact(). */
    public record Reading(List<Element> slots, long recovery, long until) {
        public static final Reading EMPTY = new Reading(List.of(), 0, 0);
    }
    record Omen(Element element,UUID owner,long expiry) {}
    record Visible(List<Omen> slots,long lastMarked) {}

    public List<Trigger> contact(long time, UUID owner, Element element) {
        if (time == contactTime && owner.equals(contactOwner) && element == contactElement) return List.of();
        contactTime = time;
        contactOwner = owner;
        contactElement = element;
        lastMarked = time;
        prune(time);
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).element == element) {
                int duration = slots.size() == 2
                    ? Reaction.of(slots.get(0).element, slots.get(1).element).orElseThrow().coexist() * 2 : SEED;
                slots.set(i, new Slot(element, owner, time + duration));
                return List.of();
            }
        }
        if (time < lock) return List.of();
        if (slots.isEmpty()) {
            slots.add(new Slot(element, owner, time + SEED));
            return List.of();
        }
        lock = time + ICD;
        if (slots.size() == 2) {
            Reaction first = Reaction.of(slots.get(0).element, element).orElseThrow();
            Reaction second = Reaction.of(slots.get(1).element, element).orElseThrow();
            slots.clear();
            return first.power() > second.power()
                ? List.of(new Trigger(first, 1f), new Trigger(second, .6f))
                : List.of(new Trigger(second, 1f), new Trigger(first, .6f));
        }
        Slot old = slots.get(0);
        Reaction pair = Reaction.of(old.element, element).orElseThrow();
        slots.clear();
        if (pair.coexist() > 0) {
            long until = time + pair.coexist() * 2;
            slots.add(new Slot(old.element, old.owner, until));
            slots.add(new Slot(element, owner, until));
        } else {
            slots.add(new Slot(element, owner, time + REPLACEMENT));
        }
        return List.of(new Trigger(pair, 1f));
    }

    public boolean seed(long time, UUID owner, Element element) {
        prune(time);
        if (!slots.isEmpty() || time < lock) return false;
        slots.add(new Slot(element, owner, time + SEED));
        lastMarked = time;
        return true;
    }

    public void spread(long time, UUID owner, Element element) {
        prune(time);
        if (slots.isEmpty()) seed(time,owner,element);
        else if (slots.size() == 1) {
            slots.set(0,new Slot(element,owner,time + SEED));
            lastMarked = time;
        }
    }

    Visible visible(long time) {
        prune(time);
        return new Visible(slots.stream().map(s->new Omen(s.element,s.owner,s.expiry)).toList(),lastMarked);
    }

    public List<Element> active(long time) {
        prune(time);
        return slots.stream().map(Slot::element).toList();
    }
    public Reading reading(long time) {
        List<Element> active = active(time);
        return active.isEmpty() ? Reading.EMPTY : new Reading(active, lock,
                slots.stream().mapToLong(Slot::expiry).min().orElse(0));
    }
    public boolean expired(long time) {
        prune(time);
        return slots.isEmpty() && time >= lock && time != contactTime;
    }
    private void prune(long time) { slots.removeIf(slot -> slot.expiry <= time); }
}

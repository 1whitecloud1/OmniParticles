package com.whitecloud233.modid.omniparticles.combat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.stream.IntStream;

public final class MobParticleBudgetCheck {
    private record Row(int actor, boolean eligible) {}

    public static void main(String[] args) {
        var slots = new LinkedHashMap<Integer, Row>();
        for (int count : new int[]{8, 9, 10, 11}) {
            var rows = IntStream.rangeClosed(1, count).mapToObj(i -> new Row(i, true)).toList();
            MobParticleBudget.refill(slots, rows, Row::actor, Row::eligible);
            check(slots.size() == Math.min(count, 10) && !slots.containsKey(11), "valid " + count);
        }
        var mixed = new ArrayList<Row>();
        mixed.add(new Row(0, false));
        mixed.add(new Row(1, true));
        mixed.add(new Row(1, true));
        IntStream.rangeClosed(2, 11).mapToObj(i -> new Row(i, true)).forEach(mixed::add);
        MobParticleBudget.refill(slots, mixed, Row::actor, Row::eligible);
        check(new ArrayList<>(slots.keySet()).equals(IntStream.rangeClosed(1, 10).boxed().toList()),
            "invalid and duplicate rows leave capacity for later eligible actors");
        MobParticleBudget.refill(slots, java.util.List.of(), Row::actor, Row::eligible);
        check(slots.isEmpty(), "empty snapshot drops previous targets");
        System.out.println("MobParticleBudgetCheck passed: 6/6");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}

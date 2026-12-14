package com.whitecloud233.modid.omniparticles.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DimensionSnapshotBufferCheck {
    public static void main(String[] args) {
        var owner = new UUID(0, 1);
        var other = new UUID(0, 2);
        var buffer = new DimensionSnapshotBuffer<String, String>(2, 80);
        var read = new ArrayList<String>();

        buffer.offer(owner, "nether", 7, 2, 1, "old");
        buffer.offer(owner, "nether", 7, 3, 2, "latest");
        buffer.offer(owner, "nether", 7, 2, 3, "stale");
        buffer.offer(owner, "nether", 7, 3, 4, "equal stale");
        buffer.offer(owner, "overworld", 7, 1, 3, "isolated");
        buffer.drain("overworld", 4, read::add);
        check(read, "isolated");
        buffer.drain("nether", 4, read::add);
        buffer.drain("nether", 4, read::add);
        check(read, "isolated", "latest");
        read.clear();

        buffer.offer(owner, "nether", 7, 12, 10, "previous actor");
        buffer.offer(owner, "nether", 8, 1, 10, "new actor");
        buffer.offer(other, "nether", 9, 1, 9, "expired");
        buffer.expire(90);
        buffer.drain("nether", 90, read::add);
        check(read, "new actor");
        read.clear();

        buffer.offer(owner, "one", 1, 1, 100, "first");
        buffer.offer(owner, "two", 1, 1, 100, "second");
        buffer.offer(owner, "one", 1, 2, 101, "first updated");
        buffer.offer(owner, "three", 1, 1, 102, "third");
        buffer.drain("one", 103, read::add);
        buffer.drain("two", 103, read::add);
        buffer.drain("three", 183, read::add);
        check(read, "second");
        read.clear();

        buffer.offer(owner, "one", 1, 2, 184, "pre-logout");
        buffer.clear();
        buffer.drain("one", 0, read::add);
        check(read);

        var growth = new DimensionSnapshotBuffer<String, String>(128, 100);
        growth.offer(owner, "one", 1, 1, 50, "growth ttl");
        growth.drain("one", 150, read::add);
        check(read, "growth ttl");
        System.out.println("DimensionSnapshotBufferCheck passed: 6 checks");
    }

    private static void check(List<String> actual, String... expected) {
        if (!actual.equals(List.of(expected))) throw new AssertionError("Expected " + List.of(expected) + ", got " + actual);
    }
}

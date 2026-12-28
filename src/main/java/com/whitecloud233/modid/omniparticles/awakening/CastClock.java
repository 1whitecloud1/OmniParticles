package com.whitecloud233.modid.omniparticles.awakening;

/** One server timeline. The client can request actions, never specify elapsed time or charge. */
final class CastClock {
    enum Action { NONE, PRIMARY, SECONDARY, BASIC, FINISH }

    static final int LENGTH = 120 * 20;
    static final int HOLD = 8;
    static final int ULTIMATE = 10 * 20;
    static final int OPEN = 22, GUARD = 30;
    final long start, until;
    private final int windup;
    private long lastTick, primaryAt, secondaryAt, basicAt, ultimateAt, finishAt, comboUntil, frenzyUntil;
    private long repeatUntil;
    private long pressedAt = -1;
    private boolean consumed;

    CastClock(long now, boolean rite) {
        start = now;
        until = now + LENGTH;
        lastTick = now - 1;
        windup = rite ? 18 : 6;
    }

    // Durations round up; individual beats round their absolute offset, not the interval.
    static int ticks(int source) { return (source * 2 + 2) / 3; }
    static int beat(int source) { return (source * 2 + 1) / 3; }
    static int echoDelay(int index) { return Math.round((index + 1) * 2.4f); }

    // The source moves projectiles, lifted bodies and the knockback lane at 30 Hz.
    // Preserve all swept substeps instead of making one longer jump per Forge tick.
    static int steps(int age) { return 1 + (age & 1); }

    boolean advance(long now) {
        if (now <= lastTick) return false;
        lastTick = now;
        return true;
    }

    int remaining(long now) { return left(Math.max(until, finishAt), now); }
    int ultimateLeft(long now) { return left(ultimateAt, now); }
    int skillLeft(long now) { return left(primaryAt, now); }
    int secondaryLeft(long now) { return left(secondaryAt, now); }
    private static int left(long deadline, long now) { return (int)Math.max(0, deadline - now); }
    boolean finishing() { return finishAt != 0; }
    int finishDelay() { return HOLD + windup; }
    boolean expired(long now) { return now >= until && !finishing(); }
    int windupAge(long now) { return (int)(now - (finishAt - windup)); }
    boolean combo(long now) { return now < comboUntil; }
    void comboUntil(long deadline) { comboUntil = deadline; }
    boolean hunting(long now) { return now < frenzyUntil; }
    void refundSkill() { primaryAt = 0; }
    void refundSecondary() { secondaryAt = 0; }
    void followUpDash(long now) { secondaryAt = now + ticks(5); }

    void frenzy(long now) {
        frenzyUntil = comboUntil = now + 100;
        basicAt = primaryAt = 0;
    }

    Action tap(long now, boolean primary) {
        if (primary && pressedAt >= 0) return Action.NONE;
        return take(now, primary ? Action.PRIMARY : Action.SECONDARY);
    }

    Action press(long now, boolean primary) {
        if (finishing() || now >= until) return Action.NONE;
        if (primary) {
            if (pressedAt < 0) {
                pressedAt = now;
                consumed = false;
            }
            return Action.NONE;
        }
        return take(now, Action.SECONDARY);
    }

    // Hold renewals arrive every four ticks. Losing focus or the release packet cannot auto-fire indefinitely.
    Action basic(long now, boolean down) {
        repeatUntil = down && !finishing() && now < until ? now + 8 : 0;
        return down ? take(now, Action.BASIC) : Action.NONE;
    }

    Action release(long now, boolean primary, boolean cancel) {
        if (!primary) return Action.NONE;
        long down = pressedAt;
        pressedAt = -1;
        if (down < 0 || cancel || consumed) return Action.NONE;
        // A release packet can arrive before the player tick on the threshold frame.
        return take(now, now - down >= HOLD ? Action.FINISH : Action.PRIMARY);
    }

    Action held(long now) {
        if (pressedAt >= 0 && !consumed && now - pressedAt >= HOLD) {
            consumed = true; // Even a locked ultimate must not fall through to a tap on release.
            Action attempt = take(now, Action.FINISH);
            if (attempt != Action.NONE) return attempt;
        }
        return now < repeatUntil ? take(now, Action.BASIC) : Action.NONE;
    }

    private Action take(long now, Action request) {
        if (finishing() || now < start || now >= until) return Action.NONE;
        switch (request) {
            case PRIMARY -> {
                if (now < primaryAt) return Action.NONE;
                primaryAt = now + (hunting(now) ? 6 : 12);
            }
            case BASIC -> {
                if (now < basicAt) return Action.NONE;
                basicAt = now + (hunting(now) ? 4 : 8);
            }
            case SECONDARY -> {
                if (now < secondaryAt) return Action.NONE;
                secondaryAt = now + 12;
            }
            case FINISH -> {
                if (now < ultimateAt) return Action.NONE;
                repeatUntil = 0;
                ultimateAt = now + ULTIMATE;
                finishAt = now + windup;
            }
            case NONE -> { return Action.NONE; }
        }
        return request;
    }

    /** Consume before invoking damage hooks. A second tick or exit cannot replay the burst. */
    boolean settle(long now) {
        if (!finishing() || now < finishAt) return false;
        finishAt = 0;
        return true;
    }
}

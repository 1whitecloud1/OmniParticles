package com.whitecloud233.modid.omniparticles.elements;

import java.util.ArrayDeque;
import java.util.Deque;

/** Persistent surplus balance is independent from both particle slots and the 100-point action mass. */
public final class Surplus {
    public static final int CAPACITY = 6000;
    private static final int[] THRESHOLD = {0,272,1072,2472,4272};
    private static final int[] DECAY = {0,12,16,35,50};
    private static final float[] SIZE = {1f,1.3f,1.8f,2.5f,3.2f};
    private static final int COMBAT_WINDOW = 20, DECAY_GRACE = 300, DECAY_STEP = 10;
    private record Receipt(long tick, int credit) {}
    private final Deque<Receipt> window = new ArrayDeque<>();
    private int balance;
    private int idle;

    public Surplus(int balance, int idle) {
        this.balance = Math.max(0, Math.min(CAPACITY, balance));
        this.idle = Math.max(0, Math.min(idle, DECAY_GRACE));
    }

    public int balance() { return balance; }
    public int idle() { return idle; }
    public int stage() {
        for (int i = THRESHOLD.length - 1; i > 0; i--) if (balance >= THRESHOLD[i]) return i;
        return 0;
    }
    public float requestedMultiplier() { return balance == CAPACITY ? 3.4f : SIZE[stage()]; }

    public int creditCombat(long now, int raw, boolean burst) {
        if (raw <= 0 || balance == CAPACITY) return 0;
        while (!window.isEmpty() && window.peekFirst().tick <= now - COMBAT_WINDOW) window.removeFirst();
        int used = window.stream().mapToInt(Receipt::credit).sum();
        int first = Math.min(raw, Math.max(0, 260 - used));
        int weighted = first + Math.round((raw - first) * .35f);
        int paid = Math.min(weighted, Math.min(Math.max(0, (burst ? 450 : 400) - used), CAPACITY - balance));
        if (paid > 0) {
            window.addLast(new Receipt(now, paid));
            balance += paid;
            idle = 0;
        }
        return paid;
    }

    public int creditAmbient(int amount, boolean party) {
        if (amount <= 0) return 0;
        int paid = Math.max(0,Math.min(amount,(party ? CAPACITY : 1071) - balance));
        balance += paid;
        if (paid > 0) idle = 0;
        return paid;
    }

    public float defend(float incoming,boolean manuallyCompressed) {
        if (!(incoming>0) || !Float.isFinite(incoming) || balance==0 || stage()<2) return incoming;
        float rate=(stage()+1)*.10f - (manuallyCompressed?.10f:0f);
        float absorbed=Math.min(incoming*rate,balance/75f);
        if(absorbed>0) {
            balance=Math.max(0,balance-(int)Math.ceil(absorbed*75d-1e-4));
            idle=0;
        }
        return Math.max(0,incoming-absorbed);
    }

    public boolean spend(int amount) {
        if (amount < 0 || amount > balance) return false;
        balance -= amount;
        return true;
    }

    public int drain() {
        int old = balance;
        balance = 0;
        return old;
    }

    public void confirmedCombat() { idle = 0; }

    public void worldTick(long now, boolean paused) {
        if (paused) return;
        idle = Math.min(DECAY_GRACE, idle + 1);
        if (idle == DECAY_GRACE && now % DECAY_STEP == 0) balance -= DECAY[stage()];
    }
}

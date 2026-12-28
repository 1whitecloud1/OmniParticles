package com.whitecloud233.modid.omniparticles.tuning;

import java.util.EnumMap;
import java.util.Map;

import static com.whitecloud233.modid.omniparticles.tuning.TuningField.*;
import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;

/** The same resolver drives the draft preview and server casts. Durations are native 20 Hz ticks. */
public final class TuningSnapshot {
    public record Timing(int ticks, Mode mode) {
        public boolean disabled() { return mode == Mode.OFF; }
        public boolean fixed() { return mode == Mode.FIXED; }
    }

    private final Map<TuningField, Value> values;

    public TuningSnapshot(TuningRules room, TuningRules player) {
        if (room.scope() != Scope.ROOM || player != null && player.scope() != Scope.PLAYER)
            throw new IllegalArgumentException("Scope mismatch");
        var merged = new EnumMap<TuningField, Value>(TuningField.class);
        switch (room.preset()) {
            case SURVIVAL -> { }
            case REDUCED -> merged.put(DAMAGE, Value.fixed(.75));
            case PRACTICE -> {
                merged.put(DAMAGE, Value.fixed(0));
                merged.put(COOLDOWN, Value.fixed(0));
            }
        }
        merged.putAll(room.values());
        if (player != null && room.personal()) player.values().forEach((field, value) -> {
            if (room.allows(field, value)) merged.put(field, value);
        });
        values = Map.copyOf(merged);
    }

    public double number(TuningField field) {
        Value value = values.get(field);
        return value != null && value.mode() == Mode.FIXED ? value.amount() : field.base;
    }

    private Value clock(TuningField field) {
        Value value = values.get(field);
        if (field.awakening()) {
            Value shared = values.get(STUDY_AWAKE);
            // An explicit follow escapes a shared fixed duration, but never a shared ban.
            if (value == null || Value.OFF.equals(shared)) value = shared;
        }
        return value == null ? Value.FOLLOW : value;
    }

    public boolean enabled(String key) {
        var field = TuningField.action(key, 0);
        return field == null || !field.clock || !clock(field).equals(Value.OFF);
    }

    public Timing preview(TuningField field) { return timing(field, field.baseTicks(), 1); }

    public Timing timing(String key, int baseTicks, float chainFactor) {
        var field = TuningField.action(key, baseTicks);
        if (field == null || !field.clock) return new Timing(Math.max(0, baseTicks), Mode.FOLLOW);
        return timing(field, baseTicks, chainFactor);
    }

    private Timing timing(TuningField field, int baseTicks, float chainFactor) {
        var value = clock(field);
        if (value.mode() == Mode.OFF) return new Timing(-1, Mode.OFF);
        if (value.mode() == Mode.FIXED) return new Timing((int) Math.round(value.amount() * 20), Mode.FIXED);
        // Avoid charging an extra tick for an exact boundary such as 60 * .85f.
        double chain = Math.round(chainFactor * 10000) / 10000.;
        double combo = switch (field) {
            case DECON_SHATTER, CANNON_METEOR, SINGULARITY_CAST, FEATHER_BARRAGE, PRISM_VOLLEY, CLAW_SLAM -> .5 + .5 * chain;
            case MIXTURE_BURST -> chain;
            default -> 1;
        };
        double scaled = Math.max(0, baseTicks) * number(COOLDOWN) * combo;
        return new Timing((int) Math.ceil(Math.min(6000, scaled) - 1e-7), Mode.FOLLOW);
    }
}

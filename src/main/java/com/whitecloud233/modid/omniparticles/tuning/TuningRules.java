package com.whitecloud233.modid.omniparticles.tuning;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Immutable, sparse page. A missing value inherits; a numeric zero is an actual override. */
public record TuningRules(Scope scope, Preset preset, boolean personal,
                          Map<TuningField, Value> values, Map<TuningField, Bounds> grants) {
    public enum Scope { ROOM, PLAYER }
    public enum Preset { SURVIVAL, REDUCED, PRACTICE }
    public enum Mode { FIXED, FOLLOW, OFF }

    public record Value(Mode mode, double amount) {
        public static final Value OFF = new Value(Mode.OFF, 0);
        public static final Value FOLLOW = new Value(Mode.FOLLOW, 0);
        public static Value fixed(double amount) { return new Value(Mode.FIXED, amount); }
    }

    public record Bounds(double low, double high) {
        public boolean contains(double value) { return low <= value && value <= high; }
        public static Bounds full(TuningField field) { return new Bounds(field.low, field.high); }
    }

    public TuningRules {
        Objects.requireNonNull(scope);
        Objects.requireNonNull(preset);
        if (scope == Scope.PLAYER && (personal || preset != Preset.SURVIVAL || !grants.isEmpty()))
            throw new IllegalArgumentException("Personal pages cannot change room options");
        var checked = new EnumMap<TuningField, Value>(TuningField.class);
        values.forEach((field, value) -> {
            if (value.mode == Mode.FIXED) checked.put(field, Value.fixed(field.checked(value.amount)));
            else if (scope == Scope.ROOM && field.clock && (value.equals(Value.OFF) || value.equals(Value.FOLLOW)))
                checked.put(field, value);
            else throw new IllegalArgumentException(field.id);
        });
        var bounds = new EnumMap<TuningField, Bounds>(TuningField.class);
        grants.forEach((field, range) -> {
            if (range.low > range.high) throw new IllegalArgumentException(field.id);
            bounds.put(field, new Bounds(field.checked(range.low), field.checked(range.high)));
        });
        values = Map.copyOf(checked);
        grants = Map.copyOf(bounds);
    }

    public static TuningRules empty(Scope scope) {
        return new TuningRules(scope, Preset.SURVIVAL, false, Map.of(), Map.of());
    }

    public TuningRules preset(Preset choice) {
        return new TuningRules(scope, choice, personal, Map.of(), grants);
    }

    public TuningRules togglePersonal() {
        return new TuningRules(scope, preset, !personal, values, grants);
    }

    public TuningRules grant(TuningField field, Bounds range) {
        var next = new EnumMap<TuningField, Bounds>(TuningField.class);
        next.putAll(grants);
        if (range == null) next.remove(field); else next.put(field, range);
        return new TuningRules(scope, preset, personal || range != null, values, next);
    }

    public TuningRules set(TuningField field, Value value) {
        var next = new EnumMap<TuningField, Value>(TuningField.class);
        next.putAll(values);
        next.put(field, value);
        return new TuningRules(scope, preset, personal, next, grants);
    }

    public TuningRules clear(Collection<TuningField> fields) {
        var next = new EnumMap<TuningField, Value>(TuningField.class);
        next.putAll(values);
        fields.forEach(next::remove);
        return new TuningRules(scope, preset, personal, next, grants);
    }

    public Bounds limits(TuningField field) {
        if (!personal || Value.OFF.equals(values.get(field)) ||
                field.awakening() && Value.OFF.equals(values.get(TuningField.STUDY_AWAKE))) return null;
        return grants.get(field);
    }

    boolean allows(TuningField field, Value value) {
        Bounds range = limits(field);
        return range != null && value.mode == Mode.FIXED && range.contains(value.amount);
    }

    /** Revocation masks a stored value without deleting it. Players may still clear dormant entries. */
    boolean permits(TuningRules before, TuningRules proposed) {
        for (var entry : proposed.values.entrySet()) {
            if (!entry.getValue().equals(before.values.get(entry.getKey())) && !allows(entry.getKey(), entry.getValue()))
                return false;
        }
        return true;
    }
}

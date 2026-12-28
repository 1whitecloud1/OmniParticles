package com.whitecloud233.modid.omniparticles.tuning;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import static com.whitecloud233.modid.omniparticles.tuning.TuningRules.*;

/** Versioned storage only. No client-supplied compound is ever merged into world or player NBT. */
final class TuningTags {
    private static final int SCHEMA = 1;
    private static final Set<String> RECORD = Set.of("schema", "revision", "current", "previous", "saved");
    private static final Set<String> ROOM = Set.of("preset", "personal", "values", "grants");
    private static final Set<String> PLAYER = Set.of("values");
    private TuningTags() {}

    static CompoundTag write(TuningRecord record) {
        var result = new CompoundTag();
        result.putInt("schema", SCHEMA);
        result.putInt("revision", record.revision());
        result.put("current", writePage(record.current()));
        if (record.previous() != null) result.put("previous", writePage(record.previous()));
        var saved = new CompoundTag();
        record.slots().forEach((slot, rules) -> saved.put(slot.toString(), writePage(rules)));
        result.put("saved", saved);
        return result;
    }

    private static CompoundTag writePage(TuningRules rules) {
        var result = new CompoundTag();
        if (rules.scope() == Scope.ROOM) {
            result.putString("preset", rules.preset().name().toLowerCase(Locale.ROOT));
            result.putBoolean("personal", rules.personal());
            var grants = new CompoundTag();
            rules.grants().forEach((field, range) -> {
                var pair = new ListTag();
                pair.add(DoubleTag.valueOf(range.low()));
                pair.add(DoubleTag.valueOf(range.high()));
                grants.put(field.id, pair);
            });
            result.put("grants", grants);
        }
        var values = new CompoundTag();
        rules.values().forEach((field, value) -> {
            if (value.mode() == Mode.FIXED) values.putDouble(field.id, value.amount());
            else values.putString(field.id, value.mode() == Mode.OFF ? "off" : "follow");
        });
        result.put("values", values);
        return result;
    }

    static TuningRecord read(Tag data, Scope scope) {
        if (data == null) return TuningRecord.empty(scope, false);
        try {
            if (!(data instanceof CompoundTag tag) || !RECORD.containsAll(tag.getAllKeys()) ||
                    !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != SCHEMA ||
                    !tag.contains("revision", Tag.TAG_INT)) throw new IllegalArgumentException();
            var current = readPage(compound(tag, "current"), scope);
            var previous = tag.contains("previous") ? readPage(compound(tag, "previous"), scope) : null;
            var slots = new HashMap<Integer, TuningRules>();
            var saved = compound(tag, "saved");
            for (String slot : saved.getAllKeys()) {
                if (slot.length() != 1 || "123".indexOf(slot) < 0) throw new IllegalArgumentException();
                slots.put(Integer.parseInt(slot), readPage(compound(saved, slot), scope));
            }
            return new TuningRecord(tag.getInt("revision"), current, previous, slots, false);
        } catch (IllegalArgumentException badRecord) {
            // The original record is retained by its owner and cannot be overwritten from the editor.
            return TuningRecord.empty(scope, true);
        }
    }

    private static CompoundTag compound(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) throw new IllegalArgumentException(key);
        return tag.getCompound(key);
    }

    private static TuningRules readPage(CompoundTag tag, Scope scope) {
        if (!tag.getAllKeys().equals(scope == Scope.ROOM ? ROOM : PLAYER)) throw new IllegalArgumentException();
        var preset = Preset.SURVIVAL;
        boolean personal = false;
        var grants = new EnumMap<TuningField, Bounds>(TuningField.class);
        if (scope == Scope.ROOM) {
            if (!tag.contains("personal", Tag.TAG_BYTE) || (tag.getByte("personal") & ~1) != 0)
                throw new IllegalArgumentException();
            personal = tag.getBoolean("personal");
            preset = switch (tag.getString("preset")) {
                case "survival" -> Preset.SURVIVAL;
                case "reduced" -> Preset.REDUCED;
                case "practice" -> Preset.PRACTICE;
                default -> throw new IllegalArgumentException();
            };
            var ranges = compound(tag, "grants");
            for (String id : ranges.getAllKeys()) {
                var pair = ranges.getList(id, Tag.TAG_DOUBLE);
                if (pair.size() != 2) throw new IllegalArgumentException(id);
                grants.put(TuningField.byId(id), new Bounds(pair.getDouble(0), pair.getDouble(1)));
            }
        }
        var values = new EnumMap<TuningField, Value>(TuningField.class);
        var raw = compound(tag, "values");
        for (String id : raw.getAllKeys()) {
            Value value = raw.contains(id, Tag.TAG_DOUBLE) ? Value.fixed(raw.getDouble(id)) : switch (raw.getString(id)) {
                case "off" -> Value.OFF;
                case "follow" -> Value.FOLLOW;
                default -> throw new IllegalArgumentException(id);
            };
            values.put(TuningField.byId(id), value);
        }
        return new TuningRules(scope, preset, personal, values, grants);
    }
}

package com.whitecloud233.modid.omniparticles.growth;

import com.whitecloud233.modid.omniparticles.mimic.MimicGrowth;
import com.whitecloud233.modid.omniparticles.persistence.MorphRecord;
import com.whitecloud233.modid.omniparticles.persistence.PlayerRecords;
import com.whitecloud233.modid.omniparticles.settings.RoomRules;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** One versioned survival record in the same player save as mass, inventory and form. */
final class GrowthProfile {
    private static final String KEY = "omniparticles:growth";
    private static final int VERSION = 1;
    final CompoundTag data;
    final CompoundTag functions, observed, inherited;
    private final CompoundTag facts;
    private List<String> slots;

    private GrowthProfile(CompoundTag data, List<String> slots) {
        this.data = data;
        this.slots = slots;
        facts = data.getCompound("known");
        functions = data.getCompound("functions");
        observed = data.getCompound("observed");
        inherited = data.getCompound("inherited");
    }

    static void freeze(ServerPlayer p) {
        if (!PlayerRecords.read(p).contains(KEY)) open(p);
    }

    static GrowthProfile open(ServerPlayer p) {
        var root = PlayerRecords.edit(p);
        if (!root.contains(KEY)) {
            var profile = create(p);
            root.put(KEY, profile.data);
            return profile;
        }
        var data = root.getCompound(KEY);
        if (data.getInt("version") != VERSION || !GrowthRules.RESERVES.contains(data.getInt("reserve"))
                || !data.contains("reserve", Tag.TAG_INT)) return null;
        for (String key : List.of("known", "functions", "observed", "inherited")) {
            if (!data.contains(key, Tag.TAG_COMPOUND)) return null;
        }
        for (String key : List.of("veteran", "allow_auto", "scan_only", "manual_function")) {
            if (!data.contains(key, Tag.TAG_BYTE)) return null;
        }
        var slots = List.of(data.getString("slots").split(",", -1));
        var filled = slots.stream().filter(s -> !s.isEmpty()).toList();
        if (slots.size() != 3 || !slots.stream().allMatch(GrowthRules::validSlot)
                || Set.copyOf(filled).size() != filled.size()) return null;
        return new GrowthProfile(data, slots);
    }

    private static GrowthProfile create(ServerPlayer p) {
        var data = new CompoundTag();
        data.putInt("version", VERSION);
        data.putInt("reserve", 25);
        data.putBoolean("allow_auto", false);
        data.putBoolean("scan_only", false);
        data.putBoolean("manual_function", true);
        for (String key : List.of("known", "functions", "observed", "inherited")) data.put(key, new CompoundTag());
        var profile = new GrowthProfile(data, GrowthRules.DEFAULT_SLOTS);
        profile.prepare(GrowthRules.DEFAULT_SLOTS);
        profile.facts.putBoolean("human", true);
        profile.facts.putBoolean("cube", true);
        // Inspect only the old room's evidence, once. Merely receiving the guide is not a career.
        boolean veteran = RoomRules.compatibility(p);
        if (veteran || RoomRules.migrated(p)) {
            var catalog = MimicGrowth.catalog(p);
            var saved = MorphRecord.read(p);
            boolean base = GrowthRules.BODIES.contains(saved.form()) || saved.form().equals("human") || saved.form().equals("boat");
            boolean mimic = saved.form().equals("block") || saved.form().equals("entity");
            var look = mimic ? MimicGrowth.active(p) : new CompoundTag();
            boolean resume = base && (saved.scale() == 1f || saved.scale() == .35f || saved.scale() == 2f)
                    || mimic && GrowthRules.validMimic(MimicGrowth.target(look), MimicGrowth.kind(look));
            veteran |= resume || !catalog.isEmpty() || hasCargo(p);
            if (veteran) {
                for (int i = 0; i < catalog.size(); i++) profile.inherit(catalog.getCompound(i));
                if (mimic) profile.inherit(look);
            }
        }
        data.putBoolean("veteran", veteran);
        if (veteran) {
            for (String key : GrowthRules.GOALS) if (!key.equals("large")) profile.facts.putBoolean(key, true);
            profile.facts.putBoolean("mixture", true);
            profile.facts.putBoolean("third", true);
        }
        return profile;
    }

    private static boolean hasCargo(ServerPlayer p) {
        var stores = p.getPersistentData().getCompound("omniparticles:mimic_v1").getCompound("Stores");
        for (String key : stores.getAllKeys()) {
            if (!stores.getCompound(key).getList("Items", Tag.TAG_COMPOUND).isEmpty()) return true;
        }
        return false;
    }

    private void inherit(CompoundTag look) {
        String target = MimicGrowth.target(look), kind = MimicGrowth.kind(look);
        if (!GrowthRules.validMimic(target, kind)) return;
        if (target.startsWith("entity|")) inherited.putBoolean(target, true);
        if (kind.equals("functional")) {
            String id = GrowthRules.id(target);
            functions.putBoolean(id, true);
            observed.putBoolean(id, true);
        }
    }

    List<String> choices(ServerPlayer p) {
        var choices = new LinkedHashSet<String>();
        for (String body : GrowthRules.BODIES) if (known(body)) choices.add(body);
        var catalog = MimicGrowth.catalog(p);
        for (int i = 0; i < catalog.size(); i++) {
            var look = catalog.getCompound(i);
            String target = MimicGrowth.target(look), kind = MimicGrowth.kind(look);
            if (GrowthRules.validMimic(target, kind) && (target.startsWith("block|") || missing(target, kind).isEmpty())) {
                choices.add(target);
            }
        }
        return List.copyOf(choices);
    }

    boolean function(String id) { return data.getBoolean("manual_function") && functions.getBoolean(id); }

    String missing(String target, String kind) {
        if (kind.equals("functional") && !function(GrowthRules.id(target))) return "functional";
        if ((kind.equals("large") || kind.equals("boss")) && !inherited.getBoolean(target)) {
            if (!known("large")) return "large";
            if (kind.equals("boss") && !known("boss|" + GrowthRules.id(target))) return "boss";
        }
        return "";
    }

    boolean known(String key) { return GrowthRules.FREE.contains(key) || facts.getBoolean(key); }
    Set<String> known() { return facts.getAllKeys(); }
    List<String> slots() { return slots; }

    void prepare(List<String> values) {
        slots = List.copyOf(values);
        data.putString("slots", String.join(",", slots));
    }

    void record(ServerPlayer p, String key) {
        if (facts.getBoolean(key)) return;
        var labels = new ArrayList<Component>();
        for (String added : GrowthRules.additions(known(), key)) {
            facts.putBoolean(added, true);
            if (GrowthRules.GOALS.contains(added)) labels.add(label(added));
        }
        if (!labels.isEmpty()) {
            var result = Component.empty().append(labels.get(0));
            for (int i = 1; i < labels.size(); i++) result.append(" / ").append(labels.get(i));
            Growth.tell(p, "learned", result);
        }
    }

    private static Component label(String key) {
        String prefix = switch (key) {
            case "small", "big", "large" -> "growth.omniparticles.name.";
            case "wings", "claw", "halo" -> "combat.omniparticles.wheel.";
            default -> GrowthRules.BODIES.contains(key) ? "form.omniparticles." : "wheel.omniparticles.";
        };
        return Component.translatable(prefix + key);
    }

    CompoundTag snapshot() {
        var view = new CompoundTag();
        view.putString("known", String.join(",", new TreeSet<>(known())));
        view.putString("slots", data.getString("slots"));
        view.putInt("reserve", data.getInt("reserve"));
        for (String key : List.of("allow_auto", "scan_only", "manual_function", "veteran"))
            view.putBoolean(key, data.getBoolean(key));
        return view;
    }
}

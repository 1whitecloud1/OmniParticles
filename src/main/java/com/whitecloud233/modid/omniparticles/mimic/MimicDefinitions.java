package com.whitecloud233.modid.omniparticles.mimic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Immutable source manifest; a journal entry is not permission to invent an unlocked appearance. */
public final class MimicDefinitions {
    public record Species(String id, int sourceNumber, String label, float width, float height, float eye,
                          int health, ResourceLocation type, ResourceLocation item,
                          ResourceLocation material, String requires, String primary, String secondary, Set<String> traits) {
        public String titleKey() { return "mimic.omniparticles.species." + id; }
        public net.minecraft.network.chat.Component title() { return net.minecraft.network.chat.Component.translatable(titleKey()); }
        public boolean present() { return type != null && BuiltInRegistries.ENTITY_TYPE.containsKey(type); }
        public boolean has(String trait) { return traits.contains(trait); }
    }

    private static final Map<String, Species> BY_ID = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Species> DIRECT = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Species> ITEMS = new LinkedHashMap<>();
    private static final List<List<String>> FAMILIES;

    static {
        for (var entry : read("entities.json").getAsJsonArray("entries")) {
            var json = entry.getAsJsonObject();
            Set<String> traits = new TreeSet<>();
            for (var trait : json.getAsJsonArray("traits")) traits.add(trait.getAsString());
            var row = new Species(str(json, "id"), json.get("number").getAsInt(), str(json, "name"),
                json.get("width").getAsFloat(), json.get("height").getAsFloat(), json.get("eye").getAsFloat(),
                json.get("health").getAsInt(), id(json, "type"), id(json, "item"), id(json, "material"),
                str(json, "requires"), str(json, "main"), str(json, "alt"), Set.copyOf(traits));
            if (BY_ID.put(row.id(), row) != null) throw new IllegalStateException("Repeated mimic id " + row.id());
            if (row.type() != null) DIRECT.putIfAbsent(row.type(), row);
            if (row.item() != null) ITEMS.put(row.item(), row);
        }
        // 1.21 adds native equivalents. Keep the authored entries and mod entity IDs for
        // existing saves, while reading the native subjects without replacing their visuals.
        DIRECT.putIfAbsent(ResourceLocation.withDefaultNamespace("breeze"), BY_ID.get("breeze"));
        DIRECT.putIfAbsent(ResourceLocation.withDefaultNamespace("wind_charge"), BY_ID.get("wind_charge_projectile"));
        DIRECT.putIfAbsent(ResourceLocation.withDefaultNamespace("breeze_wind_charge"), BY_ID.get("breeze_wind_charge_projectile"));
        ITEMS.putIfAbsent(ResourceLocation.withDefaultNamespace("wind_charge"), BY_ID.get("wind_charge_projectile"));
        var groups = new ArrayList<List<String>>();
        for (var entry : read("block_families.json").getAsJsonArray("groups")) {
            var group = new ArrayList<String>();
            for (var key : entry.getAsJsonArray()) group.add(key.getAsString());
            groups.add(List.copyOf(group));
        }
        FAMILIES = List.copyOf(groups);
    }

    private MimicDefinitions() {}

    public static Species species(String key) { return BY_ID.get(key); }
    static Species byItem(ResourceLocation key) { return ITEMS.get(key); }
    static List<Species> sourceOrder() { return List.copyOf(BY_ID.values()); }
    static List<List<String>> blockFamilies() { return FAMILIES; }
    static Species byType(ResourceLocation key) { return DIRECT.get(key); }

    static Species species(Entity actor) {
        if (actor instanceof Rabbit rabbit && "EVIL".equals(rabbit.getVariant().name()))
            return BY_ID.get("killer_rabbit");
        if (actor instanceof WitherSkull skull && skull.isDangerous()) return BY_ID.get("wither_skull_dangerous");
        if (actor instanceof ThrownPotion bottle)
            return BY_ID.get(bottle.getItem().is(Items.LINGERING_POTION) ? "lingering_potion" : "splash_potion");
        return byType(BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()));
    }

    static boolean canRead(Entity actor) {
        if (actor instanceof net.minecraft.world.entity.player.Player) return false;
        Species known = species(actor);
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType());
        return known != null && known.present()
            || !"minecraft".equals(id.getNamespace()) && actor instanceof LivingEntity;
    }

    private static ResourceLocation id(JsonObject json, String key) {
        return json.has(key) ? ResourceLocation.parse(str(json, key)) : null;
    }
    private static String str(JsonObject json, String key) { return json.has(key) ? json.get(key).getAsString() : ""; }

    private static JsonObject read(String name) {
        try (var stream = MimicDefinitions.class.getResourceAsStream("/data/omniparticles/mimic/" + name)) {
            if (stream == null) throw new IllegalStateException("Missing mimic manifest " + name);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception error) {
            throw new IllegalStateException("Cannot read mimic manifest " + name, error);
        }
    }
}

package com.whitecloud233.modid.omniparticles.client.ui.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.util.LinkedHashSet;

/** Localized handbook resources and live Java controls. Never changes the source pages. */
public final class HandbookText {
    private HandbookText() {}

    public static JsonObject load(ResourceManager resources, String language) {
        var locales = new LinkedHashSet<String>();
        if (language.matches("[a-z0-9_-]+")) locales.add(language);
        if (language.startsWith("zh_")) locales.add("zh_cn");
        locales.add("en_us");
        locales.add("zh_cn");
        for (String locale : locales) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("omniparticles", "guide/book_" + locale + ".json");
            var file = resources.getResource(id);
            if (file.isEmpty()) continue;
            try (var reader = file.get().openAsReader()) {
                var book = JsonParser.parseReader(reader).getAsJsonObject();
                validate(book);
                return book;
            } catch (IOException | RuntimeException e) {
                LogUtils.getLogger().warn("Skipping invalid handbook resource {}", id, e);
            }
        }
        return null;
    }

    private static void validate(JsonObject root) {
        requireText(root.getAsJsonObject("book"), "title1", "content");
        if (root.getAsJsonObject("book").has("title2")) root.getAsJsonObject("book").get("title2").getAsString();
        for (var category : root.getAsJsonArray("categories")) {
            var cat = category.getAsJsonObject();
            requireText(cat, "title", "content");
            if (cat.has("icon")) cat.get("icon").getAsString();
            if (cat.getAsJsonArray("entries").size() == 0) throw new IllegalArgumentException("Empty category");
            for (var entry : cat.getAsJsonArray("entries")) {
                var item = entry.getAsJsonObject();
                requireText(item, "title");
                if (item.has("icon")) item.get("icon").getAsString();
                if (item.has("name")) item.get("name").getAsString();
                if (item.getAsJsonArray("pages").size() == 0) throw new IllegalArgumentException("Empty entry");
                for (var page : item.getAsJsonArray("pages")) {
                    var leaf = page.getAsJsonObject();
                    requireText(leaf, "content");
                    if (leaf.has("type")) leaf.get("type").getAsString();
                    if (leaf.has("subtitle")) leaf.get("subtitle").getAsString();
                    if (leaf.has("info")) leaf.get("info").getAsString();
                }
            }
        }
        if (root.getAsJsonArray("categories").size() == 0) throw new IllegalArgumentException("Empty handbook");
    }

    private static void requireText(JsonObject object, String... keys) {
        for (String key : keys) {
            if (object.get(key).getAsString().isBlank()) throw new IllegalArgumentException("Empty " + key);
        }
    }

    /** The imported pages describe Bedrock. Show the active Java bindings separately. */
    public static String controls(String entry, int page) {
        return switch (entry) {
            case "pc_forms" -> switch (page) {
                case 0 -> Component.translatable("guide.omniparticles.pc.navigation",
                        key("wheel"), key("mimic_scan"), key("size"), key("restore")).getString();
                case 1 -> Component.translatable("guide.omniparticles.pc.forms",
                        key("human"), key("cube"), key("swarm"), key("puddle"), key("boat")).getString();
                case 2 -> Component.translatable("guide.omniparticles.pc.quick",
                        key("wheel"), key("quick1"), key("quick2"), key("quick3")).getString();
                default -> "";
            };
            case "a_research" -> switch (page) {
                case 0 -> Component.translatable("guide.omniparticles.pc.research", key("wheel")).getString();
                case 1 -> Component.translatable("guide.omniparticles.pc.awakening",key("awaken"),key("secondary"),key("primary"),
                        net.minecraft.client.Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage()).getString();
                case 2 -> Component.translatable("guide.omniparticles.pc.training",key("cube"),key("posture"),key("human"),key("primary")).getString();
                default -> "";
            };
            case "pc_actions" -> switch (page) {
                case 0 -> Component.translatable("guide.omniparticles.pc.actions", key("primary"), key("secondary")).getString();
                case 1 -> Component.translatable("guide.omniparticles.pc.attachments", key("wheel"), key("hud_focus")).getString();
                case 2 -> Component.translatable("guide.omniparticles.pc.interaction",
                        key("posture"), Component.keybind("key.attack"), Component.keybind("key.use")).getString();
                case 3 -> Component.translatable("guide.omniparticles.pc.movement",
                        Component.keybind("key.jump"), Component.keybind("key.sneak"), key("primary"), key("secondary")).getString();
                default -> "";
            };
            default -> "";
        };
    }

    private static Component key(String name) {
        return Component.keybind("key.omniparticles." + name);
    }
}

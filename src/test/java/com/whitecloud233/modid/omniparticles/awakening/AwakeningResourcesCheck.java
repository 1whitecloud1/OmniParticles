package com.whitecloud233.modid.omniparticles.awakening;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.whitecloud233.modid.omniparticles.elements.Element;
import com.whitecloud233.modid.omniparticles.elements.Reaction;
import com.whitecloud233.modid.omniparticles.study.StudyPath;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Inspect the processed runtime resources, including route-specific shader names and HUD vocabulary. */
public final class AwakeningResourcesCheck {
    private static final String BASE = "/assets/omniparticles/";
    private static int programs;

    private static JsonObject json(String file) throws IOException {
        try (var in = AwakeningResourcesCheck.class.getResourceAsStream(BASE + file)) {
            if (in == null) throw new AssertionError("Missing " + file);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void exists(String file) {
        if (AwakeningResourcesCheck.class.getResource(BASE + file) == null) throw new AssertionError("Missing " + file);
    }

    private static void shader(String id) throws IOException {
        var program = json("shaders/core/awakening/" + id + ".json");
        for (var stage : List.of("vertex", "fragment")) {
            String name = program.get(stage).getAsString();
            if (!name.startsWith("omniparticles:awakening/")) throw new AssertionError("Wrong namespace " + name);
            exists("shaders/core/" + name.substring(name.indexOf(':') + 1) + (stage.equals("vertex") ? ".vsh" : ".fsh"));
        }
        programs++;
    }

    private static void label(JsonObject lang, String name) {
        String key = "study.omniparticles." + name;
        if (!lang.has(key) || lang.get(key).getAsString().isBlank()) throw new AssertionError("Missing " + key);
    }

    public static void main(String[] args) {
        try {
            for (var id : List.of("body", "sign", "pulse", "project", "stage")) shader(id);
            for (var id : List.of("arena", "eclipse", "stars", "swarm", "glow_stage", "glow_rite",
                    "glow_down", "glow_up", "post_light", "post_stage", "post_field", "post_idle",
                    "post_rite", "post_rite_idle")) shader(id);
            for (var name : List.of("stage_cloud", "stage_halo", "stage_seeds"))
                exists("textures/awakening/" + name + ".png");
            for (var id : StudyPath.IDS) {
                shader("field_" + id);
                if (List.of("craft", "bio", "echo").contains(id)) shader("film_" + id);
                else {
                    exists("textures/awakening/stage_" + id + ".png");
                    exists("textures/awakening/arena_" + id + ".png");
                }
                exists("awakening/" + id + ".json");
                exists("textures/awakening/rite_" + id + ".png");
            }
            exists("textures/awakening/cast_poses.png");
            exists("textures/awakening/stage_luma.png");
            for (var locale : List.of("en_us", "zh_cn")) {
                var lang = json("lang/" + locale + ".json");
                label(lang, "activated");
                String activated = lang.get("study.omniparticles.activated").getAsString();
                if (!activated.contains("%1$s") || !activated.contains("%2$s"))
                    throw new AssertionError("Missing route or duration in " + locale + " activation message");
                for (var id : StudyPath.IDS) {
                    for (var key : List.of("basic.", "skill.", "secondary.", "ultimate.", "combo.", "awake."))
                        label(lang, key + id);
                    label(lang, "effect." + id + ".5");
                }
                for (var e : Element.values()) label(lang, "aura." + e.id());
                for (var r : Reaction.values()) label(lang, "reaction." + r.name().toLowerCase(Locale.ROOT));
                for (var key : List.of("auto", "low", "high")) label(lang, "quality." + key);
                for (var key : List.of("cast.keys", "hud.cast", "cast.charging", "cast.hold", "cast.double", "cast.third"))
                    label(lang, key);
            }
        } catch (IOException error) {
            throw new AssertionError(error);
        }
        System.out.println("AwakeningResourcesCheck passed: " + programs + " programs, 6 routes, 2 languages");
    }
}

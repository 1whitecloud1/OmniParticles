package com.whitecloud233.modid.omniparticles.client.ui;

import com.whitecloud233.modid.omniparticles.client.OmniInput;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;

import java.util.Locale;

/** Client-only captions. Input and the wire protocol keep their stable, untranslated IDs. */
final class HudText {
    private HudText() {}

    static String label(String key) {
        return key.isEmpty() ? "" : Language.getInstance().getOrDefault(key);
    }

    static String skill(String id, String fallback) {
        return switch (id) {
            case "wings", "halo", "claw" -> label("combat.omniparticles.wheel." + id);
            case "deconstruct", "cannon", "singularity", "tether", "decoy", "camouflage", "scout" ->
                    label("wheel.omniparticles." + id);
            default -> fallback;
        };
    }

    static String focus(String id, boolean touch) {
        String target = id.equals("body") ? label("hud.omniparticles.focus.body") : skill(id, id);
        var binding = OmniInput.binding("hud_focus");
        if (touch || binding == null || binding.isUnbound()) {
            return I18n.get("hud.omniparticles.focus.switch", target);
        }
        return I18n.get("hud.omniparticles.focus.keyboard", binding.getTranslatedKeyMessage().getString(), target);
    }

    static String distance(double blocks) {
        return I18n.get("hud.omniparticles.distance", String.format(Locale.ROOT, "%.1f", blocks));
    }

    static String countdown(int ticks) {
        return I18n.get("hud.omniparticles.countdown", String.format(Locale.ROOT, "%.1f", ticks / 20.0));
    }

    /** Authored templates are signed build inputs. Address their labels by node, not by source text. */
    static String template(Language language, String path, String fallback) {
        if (fallback.isEmpty()) return fallback;
        String key = switch (path) {
            case "panel/badge", "wheel/title" -> "wheel.omniparticles.name";
            case "panel/compressed/violet" -> "hud.omniparticles.scene.panel.compressed.orange";
            case "panel/focus_guide/wings/caption" -> "wheel.omniparticles.organ.wings";
            case "panel/focus_guide/claw/caption" -> "wheel.omniparticles.organ.claw";
            case "panel/focus_guide/body/caption" -> "hud.omniparticles.focus.body";
            case "panel/focus_guide/halo/caption" -> "wheel.omniparticles.organ.halo";
            case "wheel/categories/forms/caption" -> "wheel.omniparticles.forms";
            case "wheel/categories/scale/caption" -> "wheel.omniparticles.scale";
            case "wheel/categories/combat/caption" -> "wheel.omniparticles.combat";
            case "wheel/categories/mobility/caption" -> "wheel.omniparticles.mobility";
            case "wheel/categories/mixture/caption" -> "wheel.omniparticles.mixture";
            case "wheel/categories/blocks/caption" -> "form.omniparticles.block";
            case "wheel/categories/entities/caption", "book/title" -> "wheel.omniparticles.entity_catalog";
            case "wheel/categories/auto/caption", "drawer/auto/caption" -> "wheel.omniparticles.automation";
            case "wheel/pins/heading" -> "wheel.omniparticles.pin_team";
            case "wheel/organs/heading" -> "wheel.omniparticles.organs";
            case "wheel/elements/steam/caption" -> "wheel.omniparticles.short.coat.steam";
            case "wheel/elements/storm/caption" -> "wheel.omniparticles.short.coat.storm";
            case "wheel/elements/pulse/caption" -> "wheel.omniparticles.short.coat.pulse";
            case "wheel/elements/lantern/caption" -> "wheel.omniparticles.short.coat.lantern";
            case "wheel/elements/water/caption" -> "wheel.omniparticles.short.coat.water";
            case "wheel/elements/amber/caption" -> "wheel.omniparticles.short.coat.amber";
            case "wheel/elements/free/caption" -> "wheel.omniparticles.short.coat.free";
            case "drawer/deck_settings/note" -> "drawer.omniparticles.settings.10";
            case "drawer/variant/caption" -> "drawer.omniparticles.catalog.29";
            case "drawer/star/caption" -> "drawer.omniparticles.catalog.28";
            case "drawer/core_ray/caption" -> "hud.omniparticles.scene.drawer.shell_ray.caption";
            case "drawer/core_book/caption" -> "hud.omniparticles.scene.drawer.shell_book.caption";
            case "drawer/shell", "drawer/core" -> "drawer.omniparticles.catalog.7";
            case "drawer/filter/caption" -> "drawer.omniparticles.settings.1";
            case "drawer/mode/caption", "book/mode/caption" -> "drawer.omniparticles.room_mode.auto";
            case "drawer/terrain/caption" -> "drawer.omniparticles.terrain";
            case "drawer/friendly_damage/caption" -> "drawer.omniparticles.friendly";
            case "cargo/close/caption" -> "hud.omniparticles.scene.book.close.caption";
            default -> "hud.omniparticles.scene." + path.replace('/', '.');
        };
        return language.getOrDefault(key, fallback);
    }
}

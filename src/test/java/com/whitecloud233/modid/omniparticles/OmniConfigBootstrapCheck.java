package com.whitecloud233.modid.omniparticles;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.whitecloud233.modid.omniparticles.settings.LayoutChoices;

/** Exercises NeoForge's real first-run correction, without reading or writing a player config. */
public final class OmniConfigBootstrapCheck {
    private OmniConfigBootstrapCheck() {}

    public static void main(String[] args) {
        var config = CommentedConfig.inMemory();
        Config.SPEC.correct(config);
        for (var row : LayoutChoices.ROWS) {
            if (row.id().equals("own_fx") || row.id().equals("first_person_border")) continue;
            String key = "device." + row.id();
            require(row.initial().equals(config.get(key)), "missing default " + key);
        }
        config.set("device.size", "1.4");
        config.set("device.input_mode", 1);
        config.set("device.offset_x", "invalid");
        Config.SPEC.correct(config);
        require("1.4".equals(config.get("device.size")), "valid user selection was overwritten");
        require("auto".equals(config.get("device.input_mode")), "wrong type not repaired");
        require("0".equals(config.get("device.offset_x")), "unknown choice not repaired");
        require(Config.SPEC.isCorrect(config), "corrected settings failed validation");
        System.out.println("OmniConfigBootstrapCheck passed: fresh defaults, valid and malformed device values");
    }

    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}

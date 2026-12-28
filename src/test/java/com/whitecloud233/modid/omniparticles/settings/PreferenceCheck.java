package com.whitecloud233.modid.omniparticles.settings;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class PreferenceCheck {
    public static void main(String[] args) {
        var switches = AutoPreferences.ROWS.stream().filter(AutoPreferences.Option::includedInAll)
                .map(AutoPreferences.Option::id).collect(Collectors.toSet());
        if (!switches.equals(Set.of("ecology", "shore"))) throw new AssertionError("Unexpected master switches");
        for (var row : AutoPreferences.ROWS) {
            if (AutoPreferences.enabled(AutoPreferences.DEFAULTS, row.id()) != row.id().equals("shore"))
                throw new AssertionError("Unexpected default for " + row.id());
            if (AutoPreferences.enabled(AutoPreferences.ALL_MASK, row.id()) != row.includedInAll())
                throw new AssertionError("Master toggle changed " + row.id());
        }
        var ids = new HashSet<String>();
        for (var row : LayoutChoices.ROWS) {
            if (!ids.add(row.id()) || !row.values().contains(row.initial()) || row.captions().size() != row.values().size())
                throw new AssertionError("Invalid local preference " + row.id());
        }
        var detail = LayoutChoices.find("awake_detail");
        if (!detail.initial().equals("auto") || !detail.values().equals(List.of("auto", "low", "high")))
            throw new AssertionError("Unexpected awakening detail options");
        for (String key : List.of("hide_awakening_intro", "hide_awakening_water")) {
            var option = LayoutChoices.find(key);
            if (!option.initial().equals("false") || !option.captions().get(option.values().indexOf("false"))
                    .equals("drawer.omniparticles.layout_value.0"))
                throw new AssertionError("Inverted visibility setting " + key);
        }
        System.out.println("PreferenceCheck passed: " + ids.size() + " device choices, independent co-op permissions");
    }
}

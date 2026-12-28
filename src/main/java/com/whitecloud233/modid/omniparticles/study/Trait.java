package com.whitecloud233.modid.omniparticles.study;

import java.util.Set;

/** Exact animal sources. The Bedrock journal spells vanilla tropical_fish without the underscore. */
enum Trait {
    GLIDE("glide", "chicken", "parrot"),
    SWIM("swim", "cod", "salmon", "tropical_fish", "pufferfish", "dolphin", "turtle", "axolotl"),
    LEAP("leap", "rabbit", "frog", "goat");

    private static final Set<String> OBSERVABLE = Set.of("cow", "pig", "sheep", "cat", "wolf", "horse", "donkey", "bee", "fox");
    final String id;
    private final Set<String> animals;

    Trait(String id, String... animals) {
        this.id = id;
        this.animals = Set.of(animals);
    }

    static String vanilla(String key) { return "tropicalfish".equals(key) ? "tropical_fish" : key; }

    static Trait source(String animal) {
        if (animal == null) return null;
        String key = vanilla(animal);
        for (Trait trait : values()) if (trait.animals.contains(key)) return trait;
        return null;
    }

    static boolean observable(String animal) {
        return animal != null && (OBSERVABLE.contains(animal) || source(animal) != null);
    }

    static Trait find(String id) {
        for (Trait trait : values()) if (trait.id.equals(id)) return trait;
        return null;
    }
}

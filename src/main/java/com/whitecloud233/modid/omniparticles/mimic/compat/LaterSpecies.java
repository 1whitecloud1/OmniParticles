package com.whitecloud233.modid.omniparticles.mimic.compat;

import com.whitecloud233.modid.omniparticles.mimic.MimicDefinitions;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/** Stable source order. Body dimensions, health and traits belong to the shared mimic manifest. */
enum LaterSpecies {
    CAMEL_HUSK(Family.GROUND, "rotten_flesh", .24, 0),
    ARMADILLO(Family.GROUND, "spider_eye", .20, 2),
    NAUTILUS(Family.SWIM, "nautilus_shell", .55, 5),
    HAPPY_GHAST(Family.FLY, "ghast_tear", .12, 0),
    GHASTLING(Family.FLY, "snowball", .20, 0),
    COPPER_GOLEM(Family.GROUND, "copper_block", .23, 4),
    ZOMBIE_NAUTILUS(Family.SWIM, "pufferfish", .55, 5),
    BOGGED(Family.HOSTILE, "brown_mushroom", .23, 0),
    PARCHED(Family.HOSTILE, "cactus", .25, 0),
    CREAKING(Family.HOSTILE, "dark_oak_log", .32, 2),
    OMINOUS_ITEM_SPAWNER(Family.FLY, "dropper", 0, 0),
    ELDER_GUARDIAN_GHOST(Family.FLY, "prismarine_shard", .14, 0);

    enum Family { GROUND, SWIM, FLY, HOSTILE }

    final String id = name().toLowerCase(Locale.ROOT);
    final Family family;
    final ResourceLocation catalyst;
    final double speed;
    final int armor;

    LaterSpecies(Family family, String catalyst, double speed, int armor) {
        this.family = family;
        this.catalyst = new ResourceLocation("minecraft", catalyst);
        this.speed = speed;
        this.armor = armor;
    }

    MimicDefinitions.Species body() { return MimicDefinitions.species(id); }

    static LaterSpecies fromCatalyst(ResourceLocation key) {
        for (var source : values()) if (source.catalyst.equals(key)) return source;
        return null;
    }

    int variant(int value) {
        int count = this == COPPER_GOLEM ? 4 : this == ZOMBIE_NAUTILUS ? 2 : 1;
        return value >= 0 && value < count ? value : 0;
    }

    boolean fleeting() { return this == OMINOUS_ITEM_SPAWNER || this == ELDER_GUARDIAN_GHOST; }
}

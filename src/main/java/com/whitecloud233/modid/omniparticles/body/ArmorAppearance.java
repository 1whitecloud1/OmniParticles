package com.whitecloud233.modid.omniparticles.body;

import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;

/** Stable vanilla armor material indices for the particle palette and its snapshots. */
public final class ArmorAppearance {
    private ArmorAppearance() {}

    public static int paletteIndex(ArmorMaterial material) {
        if (!(material instanceof ArmorMaterials vanilla)) return 0;
        return switch (vanilla) {
            case LEATHER -> 1;
            case CHAIN -> 2;
            case IRON -> 3;
            case GOLD -> 4;
            case DIAMOND -> 5;
            case NETHERITE -> 6;
            case TURTLE -> 7;
        };
    }
}

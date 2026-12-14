package com.whitecloud233.modid.omniparticles.body;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;

/** Stable vanilla armor material indices for the particle palette and its snapshots. */
public final class ArmorAppearance {
    private ArmorAppearance() {}

    public static int paletteIndex(Holder<ArmorMaterial> material) {
        if (material.equals(ArmorMaterials.LEATHER)) return 1;
        if (material.equals(ArmorMaterials.CHAIN)) return 2;
        if (material.equals(ArmorMaterials.IRON)) return 3;
        if (material.equals(ArmorMaterials.GOLD)) return 4;
        if (material.equals(ArmorMaterials.DIAMOND)) return 5;
        if (material.equals(ArmorMaterials.NETHERITE)) return 6;
        if (material.equals(ArmorMaterials.TURTLE)) return 7;
        return 0;
    }
}

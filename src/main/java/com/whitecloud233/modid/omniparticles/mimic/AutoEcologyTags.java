package com.whitecloud233.modid.omniparticles.mimic;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

final class AutoEcologyTags {
    static final TagKey<Biome> SNOW = biome("ecology_snow"), DRY_RUN = biome("ecology_dry_run"), GALLOP = biome("ecology_gallop");
    static final TagKey<Block> TUNNEL = block("ecology_tunnel"), DEMOLITION = block("ecology_demolition");
    private AutoEcologyTags() {}
    private static TagKey<Biome> biome(String name) { return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("omniparticles", name)); }
    private static TagKey<Block> block(String name) { return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("omniparticles", name)); }
}

package de.madbyte.finisterra.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

/** The biomes of a biome mod's region, a complete parameter list of its own like vanilla's. */
public record BiomeRegion(String id, Climate.ParameterList<Holder<Biome>> parameters) {
}

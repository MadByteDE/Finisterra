package de.madbyte.finisterra.worldgen.biome;

/** Vanilla values of the climate parameters at a horizontal position, before the island changes them. */
@FunctionalInterface
public interface TerrainSampler {
	float sample(ClimateParameter parameter, double x, double z);
}

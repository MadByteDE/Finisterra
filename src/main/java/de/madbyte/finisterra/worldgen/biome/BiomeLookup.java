package de.madbyte.finisterra.worldgen.biome;

/** The biome of a region for climate values by {@link ClimateParameter} ordinal and a depth (0 at the surface). */
@FunctionalInterface
public interface BiomeLookup {
	String biomeAt(int region, float[] climate, float depth);

	default String biomeAt(int region, float[] climate) {
		return biomeAt(region, climate, 0.0F);
	}

	/** Outside the cells of windswept targets the world may hand windswept biomes to others. */
	default String biomeOutsideWindswept(int region, float[] climate) {
		return biomeAt(region, climate);
	}
}

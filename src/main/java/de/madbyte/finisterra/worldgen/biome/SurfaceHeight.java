package de.madbyte.finisterra.worldgen.biome;

/** The surface height in blocks above the sea over the terrain-shaping parameters, at jagged peaks: tells how far a shift lifts the ground. */
@FunctionalInterface
public interface SurfaceHeight {
	/** Terrain that does not react to the climate, for layouts created without a world. */
	SurfaceHeight FLAT = (continentalness, erosion, weirdness) -> 0.0F;

	float blocks(float continentalness, float erosion, float weirdness);
}

package de.madbyte.finisterra.worldgen.biome;

/**
 * The surface height of the world's terrain in blocks above the sea, over the terrain-shaping climate parameters, at its
 * jagged peaks. Tells how far a terrain shift lifts or lowers the ground.
 */
@FunctionalInterface
public interface SurfaceHeight {
	/** Terrain that does not react to the climate, for layouts created without a world. */
	SurfaceHeight FLAT = (continentalness, erosion, weirdness) -> 0.0F;

	float blocks(float continentalness, float erosion, float weirdness);
}

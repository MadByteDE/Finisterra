package de.madbyte.finisterra.worldgen.biome;

/**
 * Moves the terrain-shaping parameters of the island to the mean of a whole vanilla world, so that an island is neither
 * all mountains nor all flat; the variety comes from the {@link TerrainWindow}. The same everywhere, so it creates no
 * edges and matches at the seam.
 */
final class TerrainNormalization {
	private final float[] offsets;

	private TerrainNormalization(float[] offsets) {
		this.offsets = offsets;
	}

	/**
	 * @param islandHalfSize half the width of the land whose distribution is corrected
	 * @param erosionShift   added to the world's mean erosion, see {@link de.madbyte.finisterra.config.Mountains}
	 */
	static TerrainNormalization measure(TerrainSampler terrain, double islandHalfSize, float erosionShift) {
		float[] offsets = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			double island = Distribution.area(terrain, parameter, islandHalfSize).mean();
			double shift = parameter == ClimateParameter.EROSION ? erosionShift : 0.0;
			offsets[parameter.ordinal()] = (float) (Distribution.world(terrain, parameter).mean() + shift - island);
		}
		return new TerrainNormalization(offsets);
	}

	float apply(ClimateParameter parameter, float vanillaValue) {
		return vanillaValue + offsets[parameter.ordinal()];
	}

	TerrainSampler applyTo(TerrainSampler terrain) {
		return (parameter, x, z) -> apply(parameter, terrain.sample(parameter, x, z));
	}
}

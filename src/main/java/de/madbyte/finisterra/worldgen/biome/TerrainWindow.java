package de.madbyte.finisterra.worldgen.biome;

import java.util.List;

/**
 * The part of the vanilla world the island reads its climate from, as the vanilla position of the island's center.
 * Chosen where the terrain varies about as much as in the whole world, so that every island offers mountains as well as
 * lowlands without stretching the terrain, which would steepen every transition between terrain types.
 */
public record TerrainWindow(int x, int z) {
	public static final TerrainWindow ORIGIN = new TerrainWindow(0, 0);
	private static final List<ClimateParameter> SCORED = List.of(ClimateParameter.CONTINENTALNESS, ClimateParameter.EROSION);
	private static final int CANDIDATES_PER_AXIS = 21;
	/** Candidates 4,096 blocks apart, the origin among them. */
	private static final int SEARCH_HALF_SIZE = 40960;
	private static final int SAMPLES_PER_AXIS = 11;

	/** The candidate whose terrain-shaping parameters vary most like the whole world's. */
	static TerrainWindow find(TerrainSampler terrain, double islandHalfSize) {
		double[] worldDeviations = SCORED.stream().mapToDouble(parameter -> Distribution.world(terrain, parameter).deviation()).toArray();
		TerrainWindow best = ORIGIN;
		double bestScore = Double.MAX_VALUE;
		int spacing = 2 * SEARCH_HALF_SIZE / (CANDIDATES_PER_AXIS - 1);
		for (int i = 0; i < CANDIDATES_PER_AXIS; i++) {
			for (int j = 0; j < CANDIDATES_PER_AXIS; j++) {
				TerrainWindow candidate = new TerrainWindow(-SEARCH_HALF_SIZE + i * spacing, -SEARCH_HALF_SIZE + j * spacing);
				double score = candidate.score(terrain, islandHalfSize, worldDeviations);
				if (score < bestScore) {
					bestScore = score;
					best = candidate;
				}
			}
		}
		return best;
	}

	/** The largest factor by which a parameter varies more or less than in the whole world, as a logarithm. */
	private double score(TerrainSampler terrain, double islandHalfSize, double[] worldDeviations) {
		double score = 0.0;
		for (int i = 0; i < SCORED.size(); i++) {
			double deviation = Distribution.sample(terrain, SCORED.get(i), x, z, islandHalfSize, SAMPLES_PER_AXIS).deviation();
			score = Math.max(score, Math.abs(Math.log(Math.max(deviation, 1.0E-6) / Math.max(worldDeviations[i], 1.0E-6))));
		}
		return score;
	}

	/** The vanilla climate as the island sees it. */
	TerrainSampler applyTo(TerrainSampler terrain) {
		return equals(ORIGIN) ? terrain : (parameter, sampleX, sampleZ) -> terrain.sample(parameter, sampleX + x, sampleZ + z);
	}
}

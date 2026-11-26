package de.madbyte.finisterra.worldgen.biome;

/** Mean and standard deviation of a climate parameter over a square sampled on a regular grid. */
record Distribution(double mean, double deviation) {
	private static final int SAMPLES_PER_AXIS = 41;
	/** Large against the scale of the climate noises, so the samples represent the whole world. */
	private static final double WORLD_HALF_SIZE = 32768.0;

	static Distribution world(TerrainSampler terrain, ClimateParameter parameter) {
		return sample(terrain, parameter, 0.0, 0.0, WORLD_HALF_SIZE, SAMPLES_PER_AXIS);
	}

	static Distribution area(TerrainSampler terrain, ClimateParameter parameter, double halfSize) {
		return sample(terrain, parameter, 0.0, 0.0, halfSize, SAMPLES_PER_AXIS);
	}

	static Distribution sample(TerrainSampler terrain, ClimateParameter parameter, double centerX, double centerZ, double halfSize,
			int samplesPerAxis) {
		double sum = 0.0;
		double sumOfSquares = 0.0;
		for (int i = 0; i < samplesPerAxis; i++) {
			for (int j = 0; j < samplesPerAxis; j++) {
				double x = centerX - halfSize + 2.0 * halfSize * i / (samplesPerAxis - 1);
				double z = centerZ - halfSize + 2.0 * halfSize * j / (samplesPerAxis - 1);
				double value = terrain.sample(parameter, x, z);
				sum += value;
				sumOfSquares += value * value;
			}
		}
		int count = samplesPerAxis * samplesPerAxis;
		double mean = sum / count;
		return new Distribution(mean, Math.sqrt(Math.max(0.0, sumOfSquares / count - mean * mean)));
	}
}

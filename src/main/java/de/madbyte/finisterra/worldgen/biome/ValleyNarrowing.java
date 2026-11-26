package de.madbyte.finisterra.worldgen.biome;

/**
 * Narrows rivers where the weirdness stays close to 0 over a wide area. Vanilla's valleys (rivers) lie where |weirdness|
 * is below {@link #VALLEY}; where the noise is flat they become lakes hundreds of blocks wide, which take a large share of
 * a small island. There the weirdness is stretched away from 0, so the valley is about as wide as at the minimum gradient;
 * narrower rivers stay as they are.
 */
final class ValleyNarrowing {
	/** Vanilla's valley slice of peaks and valleys: |weirdness| below this. */
	static final float VALLEY = 0.05F;
	/** Border between vanilla's low and mid slices; values from here on stay unchanged, so only valleys turn into lowland. */
	static final float LOW_LIMIT = 2.0F / 3.0F - 0.4F;
	private static final double MAX_STRETCH = 4.0;
	private static final double SPACING_BLOCKS = 16.0;

	private final WrappingGrid stretch;

	private ValleyNarrowing(WrappingGrid stretch) {
		this.stretch = stretch;
	}

	/**
	 * @param terrain     normalized vanilla values
	 * @param minGradient weirdness change per block below which valleys are narrowed
	 */
	static ValleyNarrowing measure(TerrainSampler terrain, double worldSize, double minGradient) {
		WrappingGrid weirdness = WrappingGrid.sample(worldSize, SPACING_BLOCKS, (x, z) -> terrain.sample(ClimateParameter.WEIRDNESS, x, z));
		int points = weirdness.points();
		float[] gradients = new float[points * points];
		for (int row = 0; row < points; row++) {
			for (int column = 0; column < points; column++) {
				double dx = weirdness.at(column + 1, row) - weirdness.at(column - 1, row);
				double dz = weirdness.at(column, row + 1) - weirdness.at(column, row - 1);
				gradients[column + row * points] = (float) (Math.hypot(dx, dz) / (2.0 * weirdness.spacing()));
			}
		}
		// Averaged over the 3 × 3 surroundings, so single points do not stand out.
		WrappingGrid gradient = weirdness.withValues(gradients);
		float[] stretch = new float[gradients.length];
		for (int row = 0; row < points; row++) {
			for (int column = 0; column < points; column++) {
				double sum = 0.0;
				for (int dz = -1; dz <= 1; dz++) {
					for (int dx = -1; dx <= 1; dx++) {
						sum += gradient.at(column + dx, row + dz);
					}
				}
				stretch[column + row * points] = (float) Math.clamp(minGradient / Math.max(sum / 9.0, 1.0E-6), 1.0, MAX_STRETCH);
			}
		}
		return new ValleyNarrowing(weirdness.withValues(stretch));
	}

	/** How strongly the weirdness is stretched away from 0 at a position inside the world (1 = unchanged). */
	float stretch(double x, double z) {
		return (float) stretch.bilinear(x, z);
	}

	/**
	 * Stretches the valley slice by {@code stretch} and compresses the low slice above it to fit, keeping the sign and the
	 * border to the mid slice; the slices keep their order.
	 */
	static float narrow(float weirdness, float stretch) {
		float magnitude = Math.abs(weirdness);
		if (stretch <= 1.0F || magnitude >= LOW_LIMIT) {
			return weirdness;
		}
		float valley = VALLEY * stretch;
		float narrowed = magnitude < VALLEY
				? magnitude * stretch
				: valley + (magnitude - VALLEY) * (LOW_LIMIT - valley) / (LOW_LIMIT - VALLEY);
		return Math.copySign(narrowed, weirdness);
	}
}

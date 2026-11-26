package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.island.IslandShape;

/**
 * Large depressions of the continentalness inside the island, raised towards land: where the continentalness smoothed
 * over {@link #SMOOTHING_BLOCKS} stays below a threshold. Small lakes average out with the land around them, and
 * depressions at the coast remain bays ({@link IslandShape#inlandShare}).
 */
final class InlandDepressions {
	private static final float RAISE_FACTOR = 2.0F;
	private static final double SMOOTHING_BLOCKS = 128.0;
	private static final double SPACING_BLOCKS = 32.0;
	private static final int BLUR_PASSES = 2;

	private final IslandShape shape;
	/** How far the smoothed continentalness falls short of the threshold; 0 elsewhere. */
	private final WrappingGrid shortfall;

	private InlandDepressions(IslandShape shape, WrappingGrid shortfall) {
		this.shape = shape;
		this.shortfall = shortfall;
	}

	/**
	 * @param terrain normalized vanilla values, land bias included
	 * @param below   smoothed continentalness below which a depression is raised
	 */
	static InlandDepressions measure(TerrainSampler terrain, IslandShape shape, float below) {
		double worldSize = 2.0 * shape.geometry().halfSize();
		WrappingGrid continentalness = WrappingGrid.sample(worldSize, SPACING_BLOCKS,
				(x, z) -> terrain.sample(ClimateParameter.CONTINENTALNESS, x, z));
		int points = continentalness.points();
		float[] values = continentalness.values();
		// Repeated box blurs approach a Gaussian; the grid wraps like the world.
		int radius = Math.max(1, (int) Math.round(SMOOTHING_BLOCKS / continentalness.spacing() / 2.0));
		for (int pass = 0; pass < BLUR_PASSES; pass++) {
			values = blur(values, points, radius, 1, points);
			values = blur(values, points, radius, points, 1);
		}
		float[] shortfall = new float[values.length];
		for (int i = 0; i < values.length; i++) {
			shortfall[i] = Math.max(0.0F, below - values[i]);
		}
		return new InlandDepressions(shape, continentalness.withValues(shortfall));
	}

	/** Box blur along one axis: {@code step} moves along it, {@code across} to the next line. */
	private static float[] blur(float[] values, int points, int radius, int step, int across) {
		float[] blurred = new float[values.length];
		for (int line = 0; line < points; line++) {
			for (int i = 0; i < points; i++) {
				float sum = 0.0F;
				for (int offset = -radius; offset <= radius; offset++) {
					sum += values[line * across + Math.floorMod(i + offset, points) * step];
				}
				blurred[line * across + i * step] = sum / (2 * radius + 1);
			}
		}
		return blurred;
	}

	/** How much the continentalness is raised at a position inside the world. */
	float raise(double x, double z) {
		double shortfallHere = shortfall.bilinear(x, z);
		return shortfallHere <= 0.0 ? 0.0F : (float) (RAISE_FACTOR * shortfallHere * shape.inlandShare(x, z));
	}

	TerrainSampler applyTo(TerrainSampler terrain) {
		return (parameter, x, z) -> {
			float value = terrain.sample(parameter, x, z);
			return parameter == ClimateParameter.CONTINENTALNESS ? value + raise(x, z) : value;
		};
	}
}

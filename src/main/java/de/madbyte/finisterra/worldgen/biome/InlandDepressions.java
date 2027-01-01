package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.island.IslandShape;

/** Raises large depressions inside the island towards land. Small lakes average out with the land around them, and depressions at the coast remain bays. */
final class InlandDepressions {
	/** From this {@code worldgen_version} on, raised depressions become flat land. */
	static final int FLAT_SINCE_WORLDGEN_VERSION = 5;
	private static final float RAISE_FACTOR = 2.0F;
	private static final double SMOOTHING_BLOCKS = 128.0;
	private static final double SPACING_BLOCKS = 32.0;
	private static final int BLUR_PASSES = 2;
	/** At least the erosion of flat land where the raise is {@link #FLAT_RAISE} or more: mountains there would end as walls at the coast. */
	private static final float FLAT_EROSION = 0.3F;
	private static final float FLAT_RAISE = 0.15F;

	private final IslandShape shape;
	/** Of the smoothed continentalness to the threshold; 0 elsewhere. */
	private final WrappingGrid shortfall;
	private final boolean flat;

	private InlandDepressions(IslandShape shape, WrappingGrid shortfall, boolean flat) {
		this.shape = shape;
		this.shortfall = shortfall;
		this.flat = flat;
	}

	/** {@code terrain} is normalized, with the land bias. */
	static InlandDepressions measure(TerrainSampler terrain, IslandShape shape, float below, boolean flat) {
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
		return new InlandDepressions(shape, continentalness.withValues(shortfall), flat);
	}

	/** {@code step} moves along the axis, {@code across} to the next line. */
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

	/** Only inside the world. */
	float raise(double x, double z) {
		double shortfallHere = shortfall.bilinear(x, z);
		return shortfallHere <= 0.0 ? 0.0F : (float) (RAISE_FACTOR * shortfallHere * shape.inlandShare(x, z));
	}

	/** With the {@link #raise} at the same place. */
	float erosion(float erosion, float raise) {
		return flat ? erosion + Math.min(1.0F, raise / FLAT_RAISE) * Math.max(0.0F, FLAT_EROSION - erosion) : erosion;
	}

	TerrainSampler applyTo(TerrainSampler terrain) {
		return (parameter, x, z) -> {
			float value = terrain.sample(parameter, x, z);
			return switch (parameter) {
				case CONTINENTALNESS -> value + raise(x, z);
				case EROSION -> erosion(value, raise(x, z));
				default -> value;
			};
		};
	}
}

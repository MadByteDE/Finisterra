package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.worldgen.island.IslandShape;

/**
 * Raises depressions inside the island towards land. With the gentle shore all of them to lowland, so the outline is the shore; before, only
 * large ones away from the coast, as small lakes average out with the land around them.
 */
final class InlandDepressions {
	private static final float RAISE_FACTOR = 2.0F;
	private static final double SMOOTHING_BLOCKS = 128.0;
	private static final double SPACING_BLOCKS = 32.0;
	private static final int BLUR_PASSES = 2;

	private final IslandShape shape;
	/** Of the smoothed continentalness to the threshold; 0 elsewhere. */
	private final WrappingGrid shortfall;
	private final float lowlandShare;

	private InlandDepressions(IslandShape shape, WrappingGrid shortfall, float lowlandShare) {
		this.shape = shape;
		this.shortfall = shortfall;
		this.lowlandShare = lowlandShare;
	}

	/** {@code terrain} is normalized, with the land bias. */
	static InlandDepressions measure(TerrainSampler terrain, IslandShape shape, InlandWater inlandWater, int worldgenVersion) {
		if (shape.geometry().gentleShore()) {
			return new InlandDepressions(shape, WrappingGrid.EMPTY, inlandWater.lowlandShare());
		}
		float below = inlandWater.depressionsBelow(worldgenVersion);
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
		return new InlandDepressions(shape, continentalness.withValues(shortfall), 0.0F);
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

	/** The continentalness with the {@link #raise} and the coast position of the same place. */
	float lift(float continentalness, float raise, double coastPosition) {
		return shape.liftToLowland(continentalness + raise, coastPosition, lowlandShare);
	}

	TerrainSampler applyTo(TerrainSampler terrain) {
		return (parameter, x, z) -> {
			float value = terrain.sample(parameter, x, z);
			return parameter == ClimateParameter.CONTINENTALNESS ? lift(value, raise(x, z), shape.coastPosition(x, z)) : value;
		};
	}
}

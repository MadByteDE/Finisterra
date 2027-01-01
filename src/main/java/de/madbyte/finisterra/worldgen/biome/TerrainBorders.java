package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.island.IslandShape;

/**
 * Draws the borders between cells to rivers and the feet of mountains: a position prefers cells whose feature point lies in the same
 * landscape. Details: docs/agents/biome-layout.md.
 */
final class TerrainBorders {
	static final int SINCE_WORLDGEN_VERSION = 5;
	/** One landscape everywhere. */
	static final TerrainBorders NONE = new TerrainBorders(WrappingGrid.EMPTY, WrappingGrid.EMPTY);
	/** In cell sizes: how much closer a cell across a river or at another height has to be. */
	private static final double PENALTY = 1.0;
	private static final double SPACING_BLOCKS = 16.0;
	/** Of the smoothed ground above the sea. */
	private static final double MOUNTAIN_HEIGHT = 35.0;

	/** Rivers lie where the weirdness changes its sign, so it tells their banks apart. */
	record Landscape(boolean positiveBank, boolean mountain) {
		/** In cell sizes. */
		double distance(Landscape other) {
			return (positiveBank == other.positiveBank ? 0.0 : PENALTY) + (mountain == other.mountain ? 0.0 : PENALTY);
		}
	}

	private final WrappingGrid weirdness;
	private final WrappingGrid height;

	private TerrainBorders(WrappingGrid weirdness, WrappingGrid height) {
		this.weirdness = weirdness;
		this.height = height;
	}

	static TerrainBorders measure(TerrainModel terrain, IslandShape shape, double worldSize) {
		TerrainSampler climate = terrain.climate();
		WrappingGrid weirdness = WrappingGrid.sample(worldSize, SPACING_BLOCKS, (x, z) -> climate.sample(ClimateParameter.WEIRDNESS, x, z));
		WrappingGrid height = WrappingGrid.sample(worldSize, SPACING_BLOCKS, (x, z) -> {
			double coastPosition = shape.coastPosition(x, z);
			return terrain.surface().blocks(shape.continentalness(climate.sample(ClimateParameter.CONTINENTALNESS, x, z), coastPosition),
					shape.erosion(climate.sample(ClimateParameter.EROSION, x, z), coastPosition), (float) weirdness.bilinear(x, z));
		});
		return new TerrainBorders(weirdness, height.smoothed());
	}

	Landscape at(double x, double z) {
		return new Landscape(weirdness.bilinear(x, z) > 0.0, height.bilinear(x, z) > MOUNTAIN_HEIGHT);
	}

	/** The largest {@link Landscape#distance}. */
	double maxDistance() {
		return this == NONE ? 0.0 : 2.0 * PENALTY;
	}
}

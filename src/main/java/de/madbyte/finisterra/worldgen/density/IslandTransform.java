package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.island.IslandShape;

/** What the island does to a climate parameter of the terrain. */
public enum IslandTransform {
	/** The coastal profile, see {@link IslandShape#continentalness}. */
	CONTINENTALNESS(IslandShape.OPEN_OCEAN_CONTINENTALNESS, IslandShape.SHORE_CONTINENTALNESS) {
		@Override
		public ColumnTransform of(IslandShape shape) {
			return (blockX, blockZ) -> {
				double position = shape.coastPosition(blockX, blockZ);
				return shape.isClearOfCoast(position) ? ColumnTransform.ValueFunction.IDENTITY : value -> shape.continentalness(value, position);
			};
		}
	},
	/** The coastal lowland, see {@link IslandShape#erosion}. */
	EROSION(0.1F, 0.1F) {
		@Override
		public ColumnTransform of(IslandShape shape) {
			return (blockX, blockZ) -> {
				double position = shape.coastPosition(blockX, blockZ);
				return shape.isClearOfCoast(position) ? ColumnTransform.ValueFunction.IDENTITY : value -> shape.erosion(value, position);
			};
		}
	};

	/** Values the transform may produce beyond the range of its input. */
	private final float min;
	private final float max;

	IslandTransform(float min, float max) {
		this.min = min;
		this.max = max;
	}

	public abstract ColumnTransform of(IslandShape shape);

	public float min() {
		return min;
	}

	public float max() {
		return max;
	}
}

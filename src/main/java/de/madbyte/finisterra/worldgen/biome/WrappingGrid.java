package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.function.DoubleBinaryOperator;

/** Values on a square grid over the whole world, wrapping like it, interpolated bilinearly in between. */
record WrappingGrid(int points, double spacing, double halfSize, float[] values) {
	/** Large worlds are sampled more coarsely, so the layout stays fast. */
	private static final int MAX_POINTS_PER_AXIS = 256;

	/** @param sampler the value at a position in world coordinates */
	static WrappingGrid sample(double worldSize, double minSpacing, DoubleBinaryOperator sampler) {
		int points = (int) Math.min(MAX_POINTS_PER_AXIS, Math.ceil(worldSize / minSpacing));
		double spacing = worldSize / points;
		double halfSize = worldSize / 2.0;
		float[] values = new float[points * points];
		for (int row = 0; row < points; row++) {
			for (int column = 0; column < points; column++) {
				values[column + row * points] = (float) sampler.applyAsDouble(column * spacing - halfSize, row * spacing - halfSize);
			}
		}
		return new WrappingGrid(points, spacing, halfSize, values);
	}

	WrappingGrid withValues(float[] newValues) {
		return new WrappingGrid(points, spacing, halfSize, newValues);
	}

	float at(int column, int row) {
		return at(values, points, column, row);
	}

	double bilinear(double x, double z) {
		return bilinear(values, points, (x + halfSize) / spacing, (z + halfSize) / spacing);
	}

	/** Values of a square grid that wraps, {@code column + row · points}, interpolated at grid coordinates. */
	static double bilinear(float[] values, int points, double gridX, double gridZ) {
		int column = (int) Math.floor(gridX);
		int row = (int) Math.floor(gridZ);
		double top = Interpolation.lerp(gridX - column, at(values, points, column, row), at(values, points, column + 1, row));
		double bottom = Interpolation.lerp(gridX - column, at(values, points, column, row + 1), at(values, points, column + 1, row + 1));
		return Interpolation.lerp(gridZ - row, top, bottom);
	}

	private static float at(float[] values, int points, int column, int row) {
		return values[Math.floorMod(column, points) + Math.floorMod(row, points) * points];
	}
}

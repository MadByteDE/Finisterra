package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

/**
 * Temperature and humidity of the sea around the island: a field smoothed across the range centers of the island cells,
 * so oceans match the land next to them and fade between warm and cold.
 */
final class OceanClimate {
	/**
	 * Averaging passes over the ocean cells with the island cells held fixed. Enough passes approach the harmonic
	 * interpolation between the island cells, which, unlike copying the nearest island cell outwards, forms no streaks.
	 */
	private static final int SMOOTHING_PASSES = 150;
	/** Half width of the band around the smoothed center; some vanilla variation remains within it. */
	private static final float BAND_HALF_WIDTH = 0.15F;

	private final double cellSize;
	private final int cellsPerAxis;
	private final float[] temperature;
	private final float[] humidity;

	private OceanClimate(double cellSize, int cellsPerAxis, float[] temperature, float[] humidity) {
		this.cellSize = cellSize;
		this.cellsPerAxis = cellsPerAxis;
		this.temperature = temperature;
		this.humidity = humidity;
	}

	/** @param islandBoxes climate box per cell, null for cells off the island */
	static OceanClimate of(int cellsPerAxis, double cellSize, ClimateBox[] islandBoxes) {
		ClimateBox[] nearest = nearestIslandBoxes(cellsPerAxis, islandBoxes);
		return new OceanClimate(cellSize, cellsPerAxis, smoothed(cellsPerAxis, islandBoxes, nearest, ClimateParameter.TEMPERATURE),
				smoothed(cellsPerAxis, islandBoxes, nearest, ClimateParameter.HUMIDITY));
	}

	/** The narrow range around the smoothed center at a position (0 to the world size), bilinear between cell centers. */
	ClimateRange rangeAt(ClimateParameter parameter, double u, double v) {
		float[] centers = parameter == ClimateParameter.TEMPERATURE ? temperature : humidity;
		float center = (float) bilinear(centers, u / cellSize - 0.5, v / cellSize - 0.5);
		return new ClimateRange(center - BAND_HALF_WIDTH, center + BAND_HALF_WIDTH);
	}

	private double bilinear(float[] values, double gridX, double gridZ) {
		int column = (int) Math.floor(gridX);
		int row = (int) Math.floor(gridZ);
		double top = Interpolation.lerp(gridX - column, at(values, column, row), at(values, column + 1, row));
		double bottom = Interpolation.lerp(gridX - column, at(values, column, row + 1), at(values, column + 1, row + 1));
		return Interpolation.lerp(gridZ - row, top, bottom);
	}

	private float at(float[] values, int column, int row) {
		return values[Math.floorMod(column, cellsPerAxis) + Math.floorMod(row, cellsPerAxis) * cellsPerAxis];
	}

	/** Starting values for the smoothing: breadth-first from all island cells at once over the wrapping grid. */
	private static ClimateBox[] nearestIslandBoxes(int cellsPerAxis, ClimateBox[] islandBoxes) {
		ClimateBox[] nearest = islandBoxes.clone();
		Queue<Integer> queue = new ArrayDeque<>();
		for (int cell = 0; cell < nearest.length; cell++) {
			if (nearest[cell] != null) {
				queue.add(cell);
			}
		}
		if (queue.isEmpty()) {
			Arrays.fill(nearest, ClimateBox.UNCONSTRAINED);
			return nearest;
		}
		while (!queue.isEmpty()) {
			int cell = queue.remove();
			for (int neighbour : neighbours(cellsPerAxis, cell)) {
				if (nearest[neighbour] == null) {
					nearest[neighbour] = nearest[cell];
					queue.add(neighbour);
				}
			}
		}
		return nearest;
	}

	private static float[] smoothed(int cellsPerAxis, ClimateBox[] islandBoxes, ClimateBox[] nearest, ClimateParameter parameter) {
		float[] values = new float[nearest.length];
		for (int cell = 0; cell < values.length; cell++) {
			values[cell] = nearest[cell].get(parameter).center();
		}
		for (int pass = 0; pass < SMOOTHING_PASSES; pass++) {
			float[] previous = values.clone();
			for (int cell = 0; cell < values.length; cell++) {
				if (islandBoxes[cell] == null) {
					float sum = previous[cell];
					for (int neighbour : neighbours(cellsPerAxis, cell)) {
						sum += previous[neighbour];
					}
					values[cell] = sum / 5.0F;
				}
			}
		}
		return values;
	}

	private static int[] neighbours(int cellsPerAxis, int cell) {
		int column = cell % cellsPerAxis;
		int row = cell / cellsPerAxis;
		return new int[] {
				Math.floorMod(column - 1, cellsPerAxis) + row * cellsPerAxis,
				Math.floorMod(column + 1, cellsPerAxis) + row * cellsPerAxis,
				column + Math.floorMod(row - 1, cellsPerAxis) * cellsPerAxis,
				column + Math.floorMod(row + 1, cellsPerAxis) * cellsPerAxis
		};
	}
}

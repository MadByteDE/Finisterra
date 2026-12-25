package de.madbyte.finisterra.worldgen.biome;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

/**
 * Temperature and humidity of the sea around the island: a field smoothed across the range centers of the island cells,
 * so oceans match the land next to them and fade between warm and cold.
 */
final class OceanClimate {
	/** Averaging passes over the ocean cells, enough to come close to a harmonic interpolation between the island cells, which has no streaks. */
	private static final int SMOOTHING_PASSES = 150;
	/** Half width of the band around the smoothed center; some vanilla variation remains within it. */
	private static final float BAND_HALF_WIDTH = 0.15F;

	private final CellGrid grid;
	private final float[] temperature;
	private final float[] humidity;

	private OceanClimate(CellGrid grid, float[] temperature, float[] humidity) {
		this.grid = grid;
		this.temperature = temperature;
		this.humidity = humidity;
	}

	/** @param targets per grid cell, null off the island */
	static OceanClimate of(CellGrid grid, BiomePlacer.CellTarget[] targets) {
		ClimateBox[] islandBoxes = Arrays.stream(targets).map(placed -> placed == null ? null : placed.box().climate()).toArray(ClimateBox[]::new);
		ClimateBox[] nearest = nearestIslandBoxes(grid, islandBoxes);
		return new OceanClimate(grid, smoothed(grid, islandBoxes, nearest, ClimateParameter.TEMPERATURE),
				smoothed(grid, islandBoxes, nearest, ClimateParameter.HUMIDITY));
	}

	/** The narrow range around the smoothed center at a position (0 to the world size), bilinear between cell centers. */
	ClimateRange rangeAt(ClimateParameter parameter, double u, double v) {
		float[] centers = parameter == ClimateParameter.TEMPERATURE ? temperature : humidity;
		float center = (float) WrappingGrid.bilinear(centers, grid.cellsPerAxis(), u / grid.cellSize() - 0.5, v / grid.cellSize() - 0.5);
		return new ClimateRange(center - BAND_HALF_WIDTH, center + BAND_HALF_WIDTH);
	}

	/** Starting values for the smoothing: breadth-first from all island cells at once over the wrapping grid. */
	private static ClimateBox[] nearestIslandBoxes(CellGrid grid, ClimateBox[] islandBoxes) {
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
			for (int neighbour : neighbours(grid, cell)) {
				if (nearest[neighbour] == null) {
					nearest[neighbour] = nearest[cell];
					queue.add(neighbour);
				}
			}
		}
		return nearest;
	}

	private static float[] smoothed(CellGrid grid, ClimateBox[] islandBoxes, ClimateBox[] nearest, ClimateParameter parameter) {
		float[] values = new float[nearest.length];
		for (int cell = 0; cell < values.length; cell++) {
			values[cell] = nearest[cell].get(parameter).center();
		}
		for (int pass = 0; pass < SMOOTHING_PASSES; pass++) {
			float[] previous = values.clone();
			for (int cell = 0; cell < values.length; cell++) {
				if (islandBoxes[cell] == null) {
					float sum = previous[cell];
					for (int neighbour : neighbours(grid, cell)) {
						sum += previous[neighbour];
					}
					values[cell] = sum / 5.0F;
				}
			}
		}
		return values;
	}

	private static int[] neighbours(CellGrid grid, int cell) {
		int column = grid.column(cell);
		int row = grid.row(cell);
		return new int[] {grid.cellAt(column - 1, row), grid.cellAt(column + 1, row), grid.cellAt(column, row - 1), grid.cellAt(column, row + 1)};
	}
}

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
	/**
	 * The sea keeps the climate of the coast this far out (from the centers of the island cells) and turns neutral over the
	 * fade width beyond, so frozen or warm oceans line the coast instead of filling the margin up to the straight fade
	 * before the seam.
	 */
	private static final double FADE_START_BLOCKS = 160.0;
	private static final double FADE_WIDTH_BLOCKS = 160.0;
	/** Temperature and humidity of the open sea: vanilla's neutral ocean. */
	private static final float OPEN_SEA = 0.0F;

	private final double cellSize;
	private final int cellsPerAxis;
	private final float[] temperature;
	private final float[] humidity;
	/** Distance of each cell from the island in blocks, between cell centers. */
	private final float[] distances;

	private OceanClimate(double cellSize, int cellsPerAxis, float[] temperature, float[] humidity, float[] distances) {
		this.cellSize = cellSize;
		this.cellsPerAxis = cellsPerAxis;
		this.temperature = temperature;
		this.humidity = humidity;
		this.distances = distances;
	}

	/** @param islandBoxes climate box per cell, null for cells off the island */
	static OceanClimate of(int cellsPerAxis, double cellSize, ClimateBox[] islandBoxes) {
		int[] steps = new int[islandBoxes.length];
		ClimateBox[] nearest = nearestIslandBoxes(cellsPerAxis, islandBoxes, steps);
		float[] distances = new float[steps.length];
		for (int cell = 0; cell < steps.length; cell++) {
			distances[cell] = (float) (steps[cell] * cellSize);
		}
		return new OceanClimate(cellSize, cellsPerAxis, smoothed(cellsPerAxis, islandBoxes, nearest, ClimateParameter.TEMPERATURE),
				smoothed(cellsPerAxis, islandBoxes, nearest, ClimateParameter.HUMIDITY), distances);
	}

	/** The narrow range around the smoothed center at a position (0 to the world size), bilinear between cell centers. */
	ClimateRange rangeAt(ClimateParameter parameter, double u, double v) {
		float[] centers = parameter == ClimateParameter.TEMPERATURE ? temperature : humidity;
		double gridX = u / cellSize - 0.5;
		double gridZ = v / cellSize - 0.5;
		double openSea = Interpolation.smoothstep((bilinear(distances, gridX, gridZ) - FADE_START_BLOCKS) / FADE_WIDTH_BLOCKS);
		float center = (float) Interpolation.lerp(openSea, bilinear(centers, gridX, gridZ), OPEN_SEA);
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

	/**
	 * Starting values for the smoothing: breadth-first from all island cells at once over the wrapping grid.
	 *
	 * @param steps filled with each cell's distance from the island in steps
	 */
	private static ClimateBox[] nearestIslandBoxes(int cellsPerAxis, ClimateBox[] islandBoxes, int[] steps) {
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
					steps[neighbour] = steps[cell] + 1;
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

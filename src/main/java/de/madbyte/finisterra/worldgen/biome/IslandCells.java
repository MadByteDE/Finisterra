package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Which island cells meet, and the land of the other grid cells. */
final class IslandCells {
	private final CellGrid grid;
	private final List<Integer> cells;
	private final IslandShape shape;
	/** Per grid cell, its index among the island cells, -1 for the others. */
	private final int[] islandIndex;

	IslandCells(CellGrid grid, List<Integer> cells, IslandShape shape) {
		this.grid = grid;
		this.cells = cells;
		this.shape = shape;
		this.islandIndex = new int[grid.cellCount()];
		Arrays.fill(islandIndex, -1);
		for (int i = 0; i < cells.size(); i++) {
			islandIndex[cells.get(i)] = i;
		}
	}

	/**
	 * Per island cell, those in the surrounding 3×3 cells and all closest to a grid cell with land but no target, where their areas meet
	 * although they can lie two cells apart.
	 */
	int[][] neighbours() {
		List<Set<Integer>> around = new ArrayList<>();
		for (int i = 0; i < cells.size(); i++) {
			Set<Integer> mutual = new LinkedHashSet<>(islandCellsWithin(cells.get(i), 1));
			mutual.remove(i);
			around.add(mutual);
		}
		for (int cell = 0; cell < grid.cellCount(); cell++) {
			if (islandIndex[cell] >= 0 || !hasLand(cell)) {
				continue;
			}
			List<Integer> closest = List.of();
			for (int ring = 1; closest.isEmpty() && ring <= grid.cellsPerAxis() / 2; ring++) {
				closest = islandCellsWithin(cell, ring);
			}
			for (int a : closest) {
				for (int b : closest) {
					if (a != b) {
						around.get(a).add(b);
					}
				}
			}
		}
		return around.stream().map(mutual -> mutual.stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
	}

	private List<Integer> islandCellsWithin(int cell, int ring) {
		return grid.cellsInRing(cell, 0, ring, other -> islandIndex[other] >= 0).stream().map(other -> islandIndex[other]).toList();
	}

	/** Tested on a 5×5 grid. */
	private boolean hasLand(int cell) {
		double minX = grid.x(cell, 0.0);
		double minZ = grid.z(cell, 0.0);
		for (int i = 0; i <= 4; i++) {
			for (int j = 0; j <= 4; j++) {
				if (shape.shoreSeaShare(minX + grid.cellSize() * i / 4.0, minZ + grid.cellSize() * j / 4.0) < 1.0) {
					return true;
				}
			}
		}
		return false;
	}

	/** Samples the land of every other grid cell and hands each sample to the closest island cell. */
	List<List<float[]>> shoreSamples(TerrainSampler terrain, ValleyNarrowing valleys, int perCell, Random random) {
		List<List<float[]>> samples = new ArrayList<>();
		cells.forEach(cell -> samples.add(new ArrayList<>()));
		if (cells.isEmpty()) {
			return samples;
		}
		int c = ClimateParameter.CONTINENTALNESS.ordinal();
		int e = ClimateParameter.EROSION.ordinal();
		int w = ClimateParameter.WEIRDNESS.ordinal();
		for (int cell = 0; cell < grid.cellCount(); cell++) {
			if (islandIndex[cell] >= 0) {
				continue;
			}
			int nearest = nearestIslandCell(cell);
			for (int sample = 0; sample < perCell; sample++) {
				double x = grid.x(cell, random.nextDouble());
				double z = grid.z(cell, random.nextDouble());
				if (shape.shoreSeaShare(x, z) > 0.0) {
					continue;
				}
				float[] values = terrain.sampleAll(x, z);
				double position = shape.coastPosition(x, z);
				values[c] = shape.continentalness(values[c], position);
				values[e] = shape.erosion(values[e], position);
				values[w] = ValleyNarrowing.narrow(values[w], valleys.stretch(x, z));
				samples.get(nearest).add(values);
			}
		}
		return samples;
	}

	/**
	 * Searched ring by ring outwards: a cell in ring r lies at least r cells away, so the search ends once r² exceeds the closest
	 * distance. The first cell on a tie.
	 */
	private int nearestIslandCell(int cell) {
		int perAxis = grid.cellsPerAxis();
		int nearest = -1;
		int nearestDistance = Integer.MAX_VALUE;
		for (int ring = 1; ring < perAxis && ring * ring <= nearestDistance; ring++) {
			for (int dz = -ring; dz <= ring; dz++) {
				int step = Math.abs(dz) == ring ? 1 : 2 * ring;
				for (int dx = -ring; dx <= ring; dx += step) {
					int x = grid.column(cell) + dx;
					int z = grid.row(cell) + dz;
					if (x < 0 || z < 0 || x >= perAxis || z >= perAxis) {
						continue;
					}
					int index = islandIndex[z * perAxis + x];
					int distance = dx * dx + dz * dz;
					if (index >= 0 && (distance < nearestDistance || distance == nearestDistance && index < nearest)) {
						nearest = index;
						nearestDistance = distance;
					}
				}
			}
		}
		return nearest;
	}
}

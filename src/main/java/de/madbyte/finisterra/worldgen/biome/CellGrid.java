package de.madbyte.finisterra.worldgen.biome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * Jittered cells that wrap with the world, each with a feature point. Positions are given as {@code u, v} from 0 to the
 * world size (world coordinates plus half the size); cell {@code column + row · cellsPerAxis}.
 */
final class CellGrid {
	/** Feature points stay in the central share of their cell, so two of them are at least 0.3 cells apart. */
	static final double FEATURE_SPREAD = 0.7;

	private final int cellsPerAxis;
	private final double cellSize;
	private final double[] featureOffsetX;
	private final double[] featureOffsetZ;

	CellGrid(int cellsPerAxis, double cellSize, double[] featureOffsetX, double[] featureOffsetZ) {
		this.cellsPerAxis = cellsPerAxis;
		this.cellSize = cellSize;
		this.featureOffsetX = featureOffsetX;
		this.featureOffsetZ = featureOffsetZ;
	}

	static CellGrid random(int cellsPerAxis, double cellSize, Random random) {
		int cells = cellsPerAxis * cellsPerAxis;
		double[] offsetX = new double[cells];
		double[] offsetZ = new double[cells];
		for (int cell = 0; cell < cells; cell++) {
			offsetX[cell] = featureOffset(random, cellSize);
			offsetZ[cell] = featureOffset(random, cellSize);
		}
		return new CellGrid(cellsPerAxis, cellSize, offsetX, offsetZ);
	}

	static double featureOffset(Random random, double cellSize) {
		return cellSize * ((1.0 - FEATURE_SPREAD) / 2.0 + random.nextDouble() * FEATURE_SPREAD);
	}

	/** The same cells with some feature points moved, as offsets within their cells. */
	CellGrid withFeatures(int[] cells, double[] offsetX, double[] offsetZ) {
		double[] newX = featureOffsetX.clone();
		double[] newZ = featureOffsetZ.clone();
		for (int i = 0; i < cells.length; i++) {
			newX[cells[i]] = offsetX[i];
			newZ[cells[i]] = offsetZ[i];
		}
		return new CellGrid(cellsPerAxis, cellSize, newX, newZ);
	}

	int cellsPerAxis() {
		return cellsPerAxis;
	}

	int cellCount() {
		return cellsPerAxis * cellsPerAxis;
	}

	double cellSize() {
		return cellSize;
	}

	double worldSize() {
		return cellsPerAxis * cellSize;
	}

	int column(int cell) {
		return cell % cellsPerAxis;
	}

	int row(int cell) {
		return cell / cellsPerAxis;
	}

	/** The cell at a column and row, across the seam. */
	int cellAt(int column, int row) {
		return Math.floorMod(column, cellsPerAxis) + Math.floorMod(row, cellsPerAxis) * cellsPerAxis;
	}

	/** World coordinates of a point {@code share} of the way across a cell, 0 at its western or northern edge. */
	double x(int cell, double share) {
		return (column(cell) + share) * cellSize - worldSize() / 2.0;
	}

	double z(int cell, double share) {
		return (row(cell) + share) * cellSize - worldSize() / 2.0;
	}

	double featureU(int cell) {
		return column(cell) * cellSize + featureOffsetX[cell];
	}

	double featureV(int cell) {
		return row(cell) * cellSize + featureOffsetZ[cell];
	}

	/** The shortest offset between two positions across the seam. */
	double wrapOffset(double offset) {
		return offset - worldSize() * Math.rint(offset / worldSize());
	}

	/**
	 * The closest feature point to a position, the distance to the second closest and to the closest one that passes
	 * {@code isIsland}, in the surrounding 3×3 cells across the seam. The island distance is infinite without one.
	 */
	Nearest nearest(double u, double v, IntPredicate isIsland) {
		int column = (int) Math.floor(u / cellSize);
		int row = (int) Math.floor(v / cellSize);
		Nearest.Builder nearest = new Nearest.Builder();
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				int cell = cellAt(column + dx, row + dz);
				double offsetX = u - ((column + dx) * cellSize + featureOffsetX[cell]);
				double offsetZ = v - ((row + dz) * cellSize + featureOffsetZ[cell]);
				nearest.add(cell, offsetX, offsetZ, isIsland.test(cell));
			}
		}
		return nearest.build();
	}

	/** {@code islandDistance} is infinite if no island cell is in the 3×3 neighbourhood. */
	record Nearest(int first, double firstOffsetX, double firstOffsetZ, double firstDistance, double secondDistance, double islandDistance) {
		private static final class Builder {
			private int first = -1;
			private double firstOffsetX;
			private double firstOffsetZ;
			private double firstSquared = Double.MAX_VALUE;
			private double secondSquared = Double.MAX_VALUE;
			private double islandSquared = Double.POSITIVE_INFINITY;

			void add(int cell, double offsetX, double offsetZ, boolean island) {
				double squared = offsetX * offsetX + offsetZ * offsetZ;
				if (island) {
					islandSquared = Math.min(islandSquared, squared);
				}
				if (squared < firstSquared) {
					secondSquared = firstSquared;
					first = cell;
					firstOffsetX = offsetX;
					firstOffsetZ = offsetZ;
					firstSquared = squared;
				} else if (squared < secondSquared) {
					secondSquared = squared;
				}
			}

			Nearest build() {
				return new Nearest(first, firstOffsetX, firstOffsetZ, Math.sqrt(firstSquared), Math.sqrt(secondSquared), Math.sqrt(islandSquared));
			}
		}
	}

	/** Cells at a grid (Chebyshev) distance between {@code minRing} and {@code maxRing} from a cell, across the seam. */
	List<Integer> cellsInRing(int center, int minRing, int maxRing, IntPredicate include) {
		List<Integer> cells = new ArrayList<>();
		int reach = Math.min(maxRing, cellsPerAxis / 2);
		for (int dz = -reach; dz <= reach; dz++) {
			for (int dx = -reach; dx <= reach; dx++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) < minRing) {
					continue;
				}
				int cell = cellAt(column(center) + dx, row(center) + dz);
				if (include.test(cell) && !cells.contains(cell)) {
					cells.add(cell);
				}
			}
		}
		return cells;
	}

	/**
	 * Per cell, the island cells whose feature point can be the nearest one to some position in it: all that may lie
	 * closer than the farthest corner of the cell is from the best candidate, plus {@code margin}.
	 */
	int[][] islandCandidates(IntPredicate isIsland, double margin) {
		int[][] candidates = new int[cellCount()][];
		boolean anyIsland = false;
		for (int cell = 0; cell < cellCount() && !anyIsland; cell++) {
			anyIsland = isIsland.test(cell);
		}
		for (int cell = 0; cell < cellCount(); cell++) {
			candidates[cell] = anyIsland ? islandCandidatesOf(cell, isIsland, margin) : new int[0];
		}
		return candidates;
	}

	private int[] islandCandidatesOf(int cell, IntPredicate isIsland, double margin) {
		double centerU = (column(cell) + 0.5) * cellSize;
		double centerV = (row(cell) + 0.5) * cellSize;
		double bound = Double.MAX_VALUE;
		List<Integer> found = new ArrayList<>();
		for (int ring = 0; ring <= cellsPerAxis / 2; ring++) {
			// Feature points of a ring lie at least this far from the cell.
			if (Math.max(0, ring - 1) * cellSize > bound + margin) {
				break;
			}
			for (int other : cellsInRing(cell, ring, ring, isIsland)) {
				double du = Math.abs(wrapOffset(featureU(other) - centerU));
				double dv = Math.abs(wrapOffset(featureV(other) - centerV));
				bound = Math.min(bound, Math.hypot(du + cellSize / 2.0, dv + cellSize / 2.0));
				found.add(other);
			}
		}
		double limit = bound + margin;
		return found.stream().filter(other -> {
			double du = Math.max(0.0, Math.abs(wrapOffset(featureU(other) - centerU)) - cellSize / 2.0);
			double dv = Math.max(0.0, Math.abs(wrapOffset(featureV(other) - centerV)) - cellSize / 2.0);
			return Math.hypot(du, dv) <= limit;
		}).mapToInt(Integer::intValue).toArray();
	}
}

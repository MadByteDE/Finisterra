package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Where each island cell lies between cold (0) and warm (1), as its rank in a field over the island. Targets cost more
 * the farther their temperature level lies from that position, so cells of similar temperature form larger regions.
 */
final class ClimateField {
	/** Cost of a target at the opposite end of the field, in units of terrain shift. */
	private static final double RANDOM_COST = 0.3;
	/** The same for a gradient, which should show although guaranteed biomes prefer their largest surface. */
	private static final double GRADIENT_COST = 2.0;
	/** Share of the smooth random field in a gradient, so the bands between levels are not straight. */
	private static final double GRADIENT_NOISE = 0.35;
	/** Cells per knot of the smooth random field. */
	private static final int CELLS_PER_KNOT = 4;

	private final double[] positions;
	private final double cost;

	private ClimateField(double[] positions, double cost) {
		this.positions = positions;
		this.cost = cost;
	}

	/**
	 * @param islandCells grid cells of the island, in the order the positions are read
	 * @param heights     mean surface height of each island cell, for the layouts by height
	 */
	static ClimateField of(CellGrid grid, List<Integer> islandCells, ClimateLayout layout, double[] heights, Random random) {
		double[] noise = smoothNoise(grid.cellsPerAxis(), random);
		double[] field = layout == ClimateLayout.RANDOM ? noise : gradientWithNoise(grid, islandCells, layout, heights, noise);
		List<Integer> byField = IntStream.range(0, islandCells.size()).boxed()
				.sorted(Comparator.comparingDouble(i -> field[islandCells.get(i)]))
				.toList();
		double[] positions = new double[islandCells.size()];
		for (int rank = 0; rank < byField.size(); rank++) {
			positions[byField.get(rank)] = byField.size() > 1 ? (double) rank / (byField.size() - 1) : 0.5;
		}
		return new ClimateField(positions, layout == ClimateLayout.RANDOM ? RANDOM_COST : GRADIENT_COST);
	}

	/** The extra cost of a temperature level in the island cell with this index. */
	double cost(int islandCell, int level) {
		return cost * Math.abs(TemperatureLevels.position(level) - positions[islandCell]);
	}

	/**
	 * The gradient over the island cells from 0 where it is coldest to 1, mixed with the noise; centers are the island's,
	 * heights the cells' mean surface heights.
	 */
	private static double[] gradientWithNoise(CellGrid grid, List<Integer> islandCells, ClimateLayout layout, double[] heights, double[] noise) {
		double halfSize = grid.worldSize() / 2.0;
		double[] depths = layout == ClimateLayout.COLD_CENTER || layout == ClimateLayout.WARM_CENTER ? depths(grid, islandCells) : null;
		double[] gradient = new double[grid.cellCount()];
		for (int i = 0; i < islandCells.size(); i++) {
			int cell = islandCells.get(i);
			double x = (grid.column(cell) + 0.5) * grid.cellSize() - halfSize;
			double z = (grid.row(cell) + 0.5) * grid.cellSize() - halfSize;
			gradient[cell] = switch (layout) {
				case RANDOM -> 0.0;
				case NORTH_SOUTH -> z;
				case WEST_EAST -> x;
				case COLD_CENTER -> -depths[cell];
				case WARM_CENTER -> depths[cell];
				case COLD_HEIGHTS -> -heights[i];
				case WARM_HEIGHTS -> heights[i];
			};
		}
		double lowest = islandCells.stream().mapToDouble(cell -> gradient[cell]).min().orElse(0.0);
		double highest = islandCells.stream().mapToDouble(cell -> gradient[cell]).max().orElse(0.0);
		double[] field = new double[gradient.length];
		for (int cell : islandCells) {
			double share = highest > lowest ? (gradient[cell] - lowest) / (highest - lowest) : 0.5;
			field[cell] = Interpolation.lerp(GRADIENT_NOISE, share, noise[cell]);
		}
		return field;
	}

	/**
	 * Distance in cells from each island cell to the nearest cell off the island, so the center layouts follow the coast all
	 * around; the distance to the island's center made the farthest lobe the whole cold or warm end.
	 */
	private static double[] depths(CellGrid grid, List<Integer> islandCells) {
		int cellsPerAxis = grid.cellsPerAxis();
		boolean[] onIsland = new boolean[grid.cellCount()];
		islandCells.forEach(cell -> onIsland[cell] = true);
		int[] offIsland = IntStream.range(0, grid.cellCount()).filter(cell -> !onIsland[cell]).toArray();
		double[] depths = new double[grid.cellCount()];
		for (int cell : islandCells) {
			double nearest = Double.MAX_VALUE;
			for (int other : offIsland) {
				int dx = Math.abs(grid.column(cell) - grid.column(other));
				int dz = Math.abs(grid.row(cell) - grid.row(other));
				nearest = Math.min(nearest, Math.hypot(Math.min(dx, cellsPerAxis - dx), Math.min(dz, cellsPerAxis - dz)));
			}
			depths[cell] = nearest;
		}
		return depths;
	}

	/** Smoothed, wrapping value noise over the cell grid. */
	private static double[] smoothNoise(int cellsPerAxis, Random random) {
		int knots = Math.max(2, Math.ceilDiv(cellsPerAxis, CELLS_PER_KNOT));
		double[] knotValues = random.doubles((long) knots * knots).toArray();
		double[] field = new double[cellsPerAxis * cellsPerAxis];
		for (int cell = 0; cell < field.length; cell++) {
			double knotX = (double) (cell % cellsPerAxis) * knots / cellsPerAxis;
			double knotZ = (double) (cell / cellsPerAxis) * knots / cellsPerAxis;
			int x0 = (int) knotX;
			int z0 = (int) knotZ;
			double tx = Interpolation.smoothstep(knotX - x0);
			double tz = Interpolation.smoothstep(knotZ - z0);
			double top = Interpolation.lerp(tx, knot(knotValues, x0, z0, knots), knot(knotValues, x0 + 1, z0, knots));
			double bottom = Interpolation.lerp(tx, knot(knotValues, x0, z0 + 1, knots), knot(knotValues, x0 + 1, z0 + 1, knots));
			field[cell] = Interpolation.lerp(tz, top, bottom);
		}
		return field;
	}

	private static double knot(double[] values, int x, int z, int knots) {
		return values[Math.floorMod(x, knots) + Math.floorMod(z, knots) * knots];
	}
}

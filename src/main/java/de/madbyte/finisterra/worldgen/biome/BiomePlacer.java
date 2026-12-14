package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * Decides which island cell gets which target and where in the cell its feature point lies. Targets go where the vanilla
 * terrain nearly fits one of their climate boxes; weights set the estimated share of the island's surface; neighbouring
 * cells lie at most {@link TemperatureLevels#MAX_STEP} temperature levels apart. Details: docs/agents/biome-layout.md.
 */
final class BiomePlacer {
	/** The target of an island cell with its box (narrowed to one temperature level), feature point and terrain shift. */
	record CellTarget(BiomeTarget target, TargetBox box, int level, double featureOffsetX, double featureOffsetZ, float[] terrainShift) {
	}

	/**
	 * @param cells                the target of each island cell, in the order of the island cells
	 * @param surfaceShares        estimated share of the island's surface per biome, largest first
	 * @param temperatureConflicts cells that had to take a level too far from a neighbour's
	 * @param unfittingGuarantees  guaranteed targets without a cell, because no free cell fit their terrain closely enough
	 */
	record Assignment(CellTarget[] cells, Map<String, Double> surfaceShares, int temperatureConflicts, List<BiomeTarget> unfittingGuarantees) {
	}

	/** From this {@code worldgen_version} on, cells are filled outwards from the assigned ones and prefer their neighbours' targets. */
	static final int GROUPED_CELLS_SINCE_WORLDGEN_VERSION = 1;
	/** Candidate feature points per cell; the best fitting one becomes the feature point. They also sample the cell's surface. */
	private static final int CANDIDATES = 16;
	/** Terrain cost below which a cell counts as a natural spot for a target. */
	private static final double NATURAL_FIT = 0.1;
	/** Terrain cost beyond which a required target gets no cell, and a cell is filled with another target that fits. */
	static final double MAX_GUARANTEED_SHIFT = 0.15;
	/** Cheapest targets per cell whose surface is estimated when filling it. */
	private static final int FILL_CANDIDATES = 10;
	/** Targets costing more than this above the cheapest one are never used to fill, so weights cannot force unfitting terrain. */
	private static final double MAX_EXTRA_FILL_COST = 0.3;
	/** How much additional cost outweighs making up a missing share (1 = a whole cell of a biome that has none yet). */
	private static final double FILL_COST_PENALTY = 3.0;
	/** Score for a target that all assigned neighbours have and that still misses part of its share (1 = a whole cell of a biome that has none yet). */
	private static final double NEIGHBOUR_BONUS = 1.0;
	/** A biome that covers this many times its share too much counts no further against a target adding more of it. */
	private static final double MAX_EXCESS = 3.0;
	/**
	 * Slope of the surface across the core's fade that a terrain shift may cause for free; each further block per block
	 * costs as much as a summed shift of 1.
	 */
	private static final double FREE_SLOPE = 0.5;

	/**
	 * The best candidate of a target in a cell at one temperature level, with its box narrowed to that level.
	 *
	 * @param terrainCost the summed shift plus its slope cost, see {@link #slopeCost}
	 * @param cost        the terrain cost plus the climate field's cost of the level
	 */
	private record Fit(int candidate, TargetBox box, int level, double terrainCost, double cost) {
	}

	private record Option<K>(K key, Fit fit) {
	}

	private record SurfaceKey(int cell, int candidate, TargetBox box) {
	}

	private final List<Integer> cells;
	private final double cellSize;
	private final double[][] candidateOffsetX;
	private final double[][] candidateOffsetZ;
	/** Normalized vanilla values per island cell, candidate and parameter ordinal. */
	private final float[][][] climate;
	/** Valley narrowing per island cell and candidate, which applies after the shift as at runtime. */
	private final float[][] stretch;
	/** Surface height per island cell and candidate, before any shift. */
	private final float[][] heights;
	private final SurfaceHeight surface;
	private final double coreFadeBlocks;
	private final ClimateField climateField;
	/** Land outside the island cells, as climate samples per nearest island cell; it has no terrain shift. */
	private final List<List<float[]>> shoreSamples;
	private final int totalSamples;
	private final BiomeLookup surfaceBiomes;
	/** Per island cell, the others whose areas can meet it. */
	private final int[][] neighbours;
	private final boolean groupCells;
	private final SurfaceTally tally = new SurfaceTally();
	private final Map<SurfaceKey, int[]> surfaces = new HashMap<>();
	/** Identity keys: hashing a target would hash all of its boxes. */
	private final Map<BiomeTarget, Fit[][]> fitsByTarget = new IdentityHashMap<>();
	private final Set<BiomeTarget> placedTargets = Collections.newSetFromMap(new IdentityHashMap<>());
	private final List<BiomeTarget> unfittingGuarantees = new ArrayList<>();
	private int temperatureConflicts;

	/**
	 * @param terrain the normalized climate at the terrain window, and the surface height that follows from it
	 * @param valleys    the narrowing of the weirdness, which follows the shift
	 * @param groupCells whether a biome's cells lie together, see {@link #GROUPED_CELLS_SINCE_WORLDGEN_VERSION}
	 */
	BiomePlacer(CellGrid grid, List<Integer> islandCells, TerrainModel terrain, ValleyNarrowing valleys, IslandShape shape,
			BiomeLookup surfaceBiomes, ClimateLayout climateLayout, boolean groupCells, Random random) {
		this.groupCells = groupCells;
		this.cells = List.copyOf(islandCells);
		this.cellSize = grid.cellSize();
		this.surfaceBiomes = surfaceBiomes;
		this.surface = terrain.surface();
		this.coreFadeBlocks = BiomeLayout.coreFadeBlocks(cellSize);
		this.candidateOffsetX = new double[cells.size()][CANDIDATES];
		this.candidateOffsetZ = new double[cells.size()][CANDIDATES];
		this.climate = new float[cells.size()][CANDIDATES][];
		this.stretch = new float[cells.size()][CANDIDATES];
		this.heights = new float[cells.size()][CANDIDATES];
		for (int i = 0; i < cells.size(); i++) {
			double minX = grid.x(cells.get(i), 0.0);
			double minZ = grid.z(cells.get(i), 0.0);
			for (int candidate = 0; candidate < CANDIDATES; candidate++) {
				candidateOffsetX[i][candidate] = CellGrid.featureOffset(random, cellSize);
				candidateOffsetZ[i][candidate] = CellGrid.featureOffset(random, cellSize);
				double x = minX + candidateOffsetX[i][candidate];
				double z = minZ + candidateOffsetZ[i][candidate];
				climate[i][candidate] = sample(terrain.climate(), x, z);
				stretch[i][candidate] = valleys.stretch(x, z);
				heights[i][candidate] = surfaceHeight(climate[i][candidate], stretch[i][candidate]);
			}
		}
		this.climateField = ClimateField.of(grid, cells, climateLayout, meanHeights(heights), random);
		int[] islandIndex = islandIndex(grid, cells);
		this.neighbours = neighbours(grid, cells, islandIndex, shape);
		this.shoreSamples = shoreSamples(grid, cells, islandIndex, terrain.climate(), valleys, shape, random);
		this.totalSamples = cells.size() * CANDIDATES + shoreSamples.stream().mapToInt(List::size).sum();
	}

	private float surfaceHeight(float[] values, float valleyStretch) {
		return surface.blocks(values[ClimateParameter.CONTINENTALNESS.ordinal()], values[ClimateParameter.EROSION.ordinal()],
				ValleyNarrowing.narrow(values[ClimateParameter.WEIRDNESS.ordinal()], valleyStretch));
	}

	private static double[] meanHeights(float[][] heights) {
		double[] means = new double[heights.length];
		for (int cell = 0; cell < heights.length; cell++) {
			for (float height : heights[cell]) {
				means[cell] += height / heights[cell].length;
			}
		}
		return means;
	}

	private static float[] sample(TerrainSampler terrain, double x, double z) {
		float[] values = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			values[parameter.ordinal()] = terrain.sample(parameter, x, z);
		}
		return values;
	}

	private static int[] islandIndex(CellGrid grid, List<Integer> cells) {
		int[] index = new int[grid.cellCount()];
		Arrays.fill(index, -1);
		for (int i = 0; i < cells.size(); i++) {
			index[cells.get(i)] = i;
		}
		return index;
	}

	/**
	 * The cells whose areas can meet: those in the surrounding 3×3 cells, and all cells closest to a grid cell with land
	 * but no target. Its land takes the climate of these cells, so their areas meet there although they can lie two cells
	 * apart, e.g. along the coast.
	 */
	private static int[][] neighbours(CellGrid grid, List<Integer> cells, int[] islandIndex, IslandShape shape) {
		List<Set<Integer>> around = new ArrayList<>();
		for (int i = 0; i < cells.size(); i++) {
			Set<Integer> mutual = new LinkedHashSet<>(islandCellsWithin(grid, islandIndex, cells.get(i), 1));
			mutual.remove(i);
			around.add(mutual);
		}
		for (int cell = 0; cell < grid.cellCount(); cell++) {
			if (islandIndex[cell] >= 0 || !hasLand(grid, cell, shape)) {
				continue;
			}
			List<Integer> closest = List.of();
			for (int ring = 1; closest.isEmpty() && ring <= grid.cellsPerAxis() / 2; ring++) {
				closest = islandCellsWithin(grid, islandIndex, cell, ring);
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

	private static List<Integer> islandCellsWithin(CellGrid grid, int[] islandIndex, int cell, int ring) {
		return grid.cellsInRing(cell, 0, ring, other -> islandIndex[other] >= 0).stream().map(other -> islandIndex[other]).toList();
	}

	/** Whether land lies anywhere in the grid cell, tested on a 5×5 grid. */
	private static boolean hasLand(CellGrid grid, int cell, IslandShape shape) {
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

	/**
	 * Samples the land of every other grid cell at the density of the island cells and hands each sample to the island
	 * cell with the closest center, with the coast's continentalness and erosion and the narrowed weirdness.
	 */
	private static List<List<float[]>> shoreSamples(CellGrid grid, List<Integer> cells, int[] islandIndex, TerrainSampler terrain,
			ValleyNarrowing valleys, IslandShape shape, Random random) {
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
			int nearest = nearestIslandCell(grid, islandIndex, cell);
			for (int sample = 0; sample < CANDIDATES; sample++) {
				double x = grid.x(cell, random.nextDouble());
				double z = grid.z(cell, random.nextDouble());
				if (shape.shoreSeaShare(x, z) > 0.0) {
					continue;
				}
				float[] values = sample(terrain, x, z);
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
	 * The island cell with the closest center, the first of the list on a tie. Searched ring by ring outwards: a cell in
	 * ring r lies at least r cells away, so the search ends once r² exceeds the closest distance found.
	 */
	private static int nearestIslandCell(CellGrid grid, int[] islandIndex, int cell) {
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

	/**
	 * Guaranteed targets first, rarest terrain first; the other cells go, in random order, to the target missing most.
	 *
	 * @param standardScale factor on the weights of standard targets, so those on the island cover the share all would have
	 */
	Assignment assign(List<BiomeTarget> guaranteed, List<BiomeTarget> available, double standardScale, Random random) {
		CellTarget[] assigned = new CellTarget[cells.size()];
		available.forEach(target -> tally.index(target.biome()));
		Map<BiomeTarget, Double> wanted = wantedCells(available, standardScale, random);
		double[] desiredSamples = new double[available.size()];
		for (BiomeTarget target : available) {
			desiredSamples[tally.index(target.biome())] = wanted.get(target) / Math.max(1, cells.size()) * totalSamples;
		}
		for (BiomeTarget target : guaranteed.stream().sorted(Comparator.comparingLong(this::naturalSpots)).toList()) {
			if (!placeGuaranteed(assigned, target)) {
				break;
			}
		}
		List<BiomeTarget> fillTargets = available.stream().filter(target -> wanted.get(target) > 0.0).toList();
		if (fillTargets.isEmpty()) {
			fillTargets = available;
		}
		for (int cell : fillOrder(assigned, random)) {
			if (assigned[cell] == null && !fillTargets.isEmpty()) {
				fill(assigned, fillTargets, cell, desiredSamples);
			}
		}
		return new Assignment(assigned, tally.shares(totalSamples), temperatureConflicts, List.copyOf(unfittingGuarantees));
	}

	/**
	 * The free cells outwards from the assigned ones, ring by ring, so that biomes grow from their cells instead of starting
	 * anew at random spots; cells out of reach follow in random order, each starting a ring of its own. Without
	 * {@link #groupCells} all in random order.
	 */
	private List<Integer> fillOrder(CellTarget[] assigned, Random random) {
		List<Integer> shuffled = new ArrayList<>(IntStream.range(0, cells.size()).boxed().toList());
		Collections.shuffle(shuffled, random);
		if (!groupCells) {
			return shuffled;
		}
		boolean[] reached = new boolean[cells.size()];
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		shuffled.stream().filter(cell -> assigned[cell] != null).forEach(cell -> {
			reached[cell] = true;
			queue.add(cell);
		});
		List<Integer> order = new ArrayList<>();
		for (int start : shuffled) {
			if (!reached[start]) {
				reached[start] = true;
				queue.add(start);
			}
			while (!queue.isEmpty()) {
				int cell = queue.poll();
				if (assigned[cell] == null) {
					order.add(cell);
				}
				for (int neighbour : neighbours[cell]) {
					if (!reached[neighbour]) {
						reached[neighbour] = true;
						queue.add(neighbour);
					}
				}
			}
		}
		return order;
	}

	/**
	 * Cells per target if the island were divided by weight. Random targets below one cell appear by chance, with that
	 * share as the probability.
	 */
	private Map<BiomeTarget, Double> wantedCells(List<BiomeTarget> available, double standardScale, Random random) {
		ToDoubleFunction<BiomeTarget> weight = target -> target.weight() * (target.tier() == BiomeTier.STANDARD ? standardScale : 1.0);
		double totalWeight = available.stream().mapToDouble(weight).sum();
		Map<BiomeTarget, Double> wanted = new IdentityHashMap<>();
		for (BiomeTarget target : available) {
			double byWeight = totalWeight > 0.0 ? cells.size() * weight.applyAsDouble(target) / totalWeight : 0.0;
			if (target.tier() == BiomeTier.RANDOM && byWeight < 1.0) {
				byWeight = random.nextDouble() < byWeight ? 1.0 : 0.0;
			}
			wanted.put(target, byWeight);
		}
		return wanted;
	}

	/**
	 * Among the free cells within {@link #maxTerrainCost}, the one where the target itself covers most of the cell,
	 * less its extra cost; without any, the target goes without a cell.
	 *
	 * @return false if no cell is free
	 */
	private boolean placeGuaranteed(CellTarget[] assigned, BiomeTarget target) {
		List<Integer> free = IntStream.range(0, cells.size()).filter(cell -> assigned[cell] == null).boxed().toList();
		List<Option<Integer>> options = options(free, cell -> fitBesideNeighbours(target, cell, assigned), cell -> fitAtAnyLevel(target, cell));
		if (options.isEmpty()) {
			return false;
		}
		options = options.stream().filter(option -> option.fit().terrainCost() <= maxTerrainCost(target)).toList();
		if (options.isEmpty()) {
			unfittingGuarantees.add(target);
			return true;
		}
		Option<Integer> best = largestOwnSurface(target, options);
		place(assigned, target, best.key(), best.fit());
		return true;
	}

	/** Required biomes may shift the terrain a little to fit; the others take only terrain that fits them naturally. */
	private static double maxTerrainCost(BiomeTarget target) {
		return target.tier() == BiomeTier.REQUIRED ? MAX_GUARANTEED_SHIFT : NATURAL_FIT;
	}

	/**
	 * Most guaranteed biomes get one cell, and its terrain decides whether they form a large area or a small patch. The
	 * cell's share of the shore does not count, so the large cells at the coast are not preferred.
	 */
	private Option<Integer> largestOwnSurface(BiomeTarget target, List<Option<Integer>> options) {
		int own = tally.index(target.biome());
		double lowestCost = options.stream().mapToDouble(option -> option.fit().cost()).min().orElseThrow();
		return highest(options, option -> {
			int[] surface = surfaceOf(option.key(), option.fit());
			long ownSamples = IntStream.range(0, CANDIDATES).filter(sample -> surface[sample] == own).count();
			return (double) ownSamples / CANDIDATES - FILL_COST_PENALTY * (option.fit().cost() - lowestCost);
		});
	}

	/** The option with the highest score, the first one on a tie. */
	private static <K> Option<K> highest(List<Option<K>> options, ToDoubleFunction<Option<K>> score) {
		Option<K> best = null;
		double bestScore = Double.NEGATIVE_INFINITY;
		for (Option<K> option : options) {
			double optionScore = score.applyAsDouble(option);
			if (optionScore > bestScore) {
				best = option;
				bestScore = optionScore;
			}
		}
		return best;
	}

	/**
	 * The fit of each key at the levels the neighbours allow. Only if none allows any, the levels are ignored, so that
	 * guaranteed targets and every cell still get a target.
	 */
	private <K> List<Option<K>> options(List<K> keys, Function<K, Fit> besideNeighbours, Function<K, Fit> atAnyLevel) {
		List<Option<K>> options = keys.stream().map(key -> new Option<>(key, besideNeighbours.apply(key))).filter(option -> option.fit() != null)
				.toList();
		if (options.isEmpty() && !keys.isEmpty()) {
			temperatureConflicts++;
			return keys.stream().map(key -> new Option<>(key, atAnyLevel.apply(key))).toList();
		}
		return options;
	}

	private void fill(CellTarget[] assigned, List<BiomeTarget> targets, int cell, double[] desiredSamples) {
		List<Option<BiomeTarget>> options = options(targets, target -> fitBesideNeighbours(target, cell, assigned), target -> fitAtAnyLevel(target, cell));
		List<Option<BiomeTarget>> fitting = options.stream()
				.filter(option -> option.fit().terrainCost() <= maxTerrainCost(option.key()))
				.toList();
		if (!fitting.isEmpty()) {
			// Biomes without a cell first, so the island shows more of them instead of a further cell of a large biome; only
			// among fitting ones, otherwise the last biome without a cell would take any cell at any cost.
			List<Option<BiomeTarget>> withoutCell = fitting.stream().filter(option -> !placedTargets.contains(option.key())).toList();
			options = withoutCell.isEmpty() ? fitting : withoutCell;
		}
		Option<BiomeTarget> best = bestBySurface(options, cell, assigned, desiredSamples);
		place(assigned, best.key(), cell, best.fit());
	}

	/**
	 * Among the cheapest options, the one whose estimated surface makes up most for the shares still missing, with a bonus
	 * for the targets of assigned neighbours, so that a biome's cells lie together.
	 */
	private Option<BiomeTarget> bestBySurface(List<Option<BiomeTarget>> options, int cell, CellTarget[] assigned, double[] desiredSamples) {
		List<Option<BiomeTarget>> cheapestFirst = options.stream()
				.sorted(Comparator.comparingDouble(option -> option.fit().cost()))
				.limit(FILL_CANDIDATES)
				.toList();
		double lowestCost = cheapestFirst.getFirst().fit().cost();
		List<Option<BiomeTarget>> affordable = cheapestFirst.stream()
				.takeWhile(option -> option.fit().cost() - lowestCost <= MAX_EXTRA_FILL_COST)
				.toList();
		return highest(affordable, option -> surfaceScore(surfaceOf(cell, option.fit()), desiredSamples)
				+ neighbourBonus(option.key(), cell, assigned, desiredSamples)
				- FILL_COST_PENALTY * (option.fit().cost() - lowestCost));
	}

	/**
	 * {@link #NEIGHBOUR_BONUS} times the share of the cell's assigned neighbours that have the target, only while its biome
	 * still misses part of its share: the bonus groups a biome's cells but does not grow it beyond its weight.
	 */
	private double neighbourBonus(BiomeTarget target, int cell, CellTarget[] assigned, double[] desiredSamples) {
		if (!groupCells || missingShare(tally.index(target.biome()), desiredSamples) <= 0.0) {
			return 0.0;
		}
		int withTarget = 0;
		int withAny = 0;
		for (int neighbour : neighbours[cell]) {
			if (assigned[neighbour] != null) {
				withAny++;
				withTarget += assigned[neighbour].target() == target ? 1 : 0;
			}
		}
		return withAny == 0 ? 0.0 : NEIGHBOUR_BONUS * withTarget / withAny;
	}

	private double surfaceScore(int[] surface, double[] desiredSamples) {
		double score = 0.0;
		for (int biome : surface) {
			score += missingShare(biome, desiredSamples) / CANDIDATES;
		}
		return score;
	}

	/** From 1 (the biome is still missing completely) down to -{@link #MAX_EXCESS}; 0 for biomes without a share. */
	private double missingShare(int biome, double[] desiredSamples) {
		if (biome >= desiredSamples.length || desiredSamples[biome] <= 0.0) {
			return 0.0;
		}
		return Math.clamp((desiredSamples[biome] - tally.samples(biome)) / desiredSamples[biome], -MAX_EXCESS, 1.0);
	}

	private void place(CellTarget[] assigned, BiomeTarget target, int cell, Fit fit) {
		float[] values = climate[cell][fit.candidate()];
		float[] shift = new float[values.length];
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			shift[parameter.ordinal()] = fit.box().climate().get(parameter).shiftInto(values[parameter.ordinal()]);
		}
		assigned[cell] = new CellTarget(target, fit.box(), fit.level(), candidateOffsetX[cell][fit.candidate()],
				candidateOffsetZ[cell][fit.candidate()], shift);
		placedTargets.add(target);
		for (int biome : surfaceOf(cell, fit)) {
			tally.add(biome);
		}
	}

	/** The cheapest fit at a level no more than {@link TemperatureLevels#MAX_STEP} from that of any assigned neighbour. */
	private Fit fitBesideNeighbours(BiomeTarget target, int cell, CellTarget[] assigned) {
		int lowest = 0;
		int highest = TemperatureLevels.COUNT - 1;
		for (int neighbour : neighbours[cell]) {
			if (assigned[neighbour] != null) {
				lowest = Math.max(lowest, assigned[neighbour].level() - TemperatureLevels.MAX_STEP);
				highest = Math.min(highest, assigned[neighbour].level() + TemperatureLevels.MAX_STEP);
			}
		}
		return cheapestFit(target, cell, lowest, highest);
	}

	private Fit fitAtAnyLevel(BiomeTarget target, int cell) {
		return cheapestFit(target, cell, 0, TemperatureLevels.COUNT - 1);
	}

	private Fit cheapestFit(BiomeTarget target, int cell, int lowestLevel, int highestLevel) {
		Fit best = null;
		for (int level = lowestLevel; level <= highestLevel; level++) {
			Fit fit = fits(target)[cell][level];
			if (fit != null && (best == null || fit.cost() < best.cost())) {
				best = fit;
			}
		}
		return best;
	}

	/** Whether some island cell has terrain that fits the target almost without a shift. */
	boolean fitsNaturally(BiomeTarget target) {
		return naturalSpots(target) > 0;
	}

	private long naturalSpots(BiomeTarget target) {
		return IntStream.range(0, cells.size())
				.filter(cell -> Arrays.stream(fits(target)[cell]).anyMatch(fit -> fit != null && fit.terrainCost() < NATURAL_FIT))
				.count();
	}

	private Fit[][] fits(BiomeTarget target) {
		return fitsByTarget.computeIfAbsent(target, this::computeFits);
	}

	/**
	 * The best candidate and box of the target for every cell and level. The terrain cost of a box is computed once for all
	 * levels it reaches into, and boxes are skipped once all their levels fit perfectly.
	 */
	private Fit[][] computeFits(BiomeTarget target) {
		List<TargetBox[]> boxesByLevel = target.boxes().stream().map(TemperatureLevels::byLevel).toList();
		Fit[][] fits = new Fit[cells.size()][TemperatureLevels.COUNT];
		for (int cell = 0; cell < cells.size(); cell++) {
			Fit[] byLevel = fits[cell];
			for (int box = 0; box < boxesByLevel.size(); box++) {
				TargetBox[] levels = boxesByLevel.get(box);
				if (!improvesAny(levels, byLevel, 0.0)) {
					continue;
				}
				ClimateBox climateBox = target.boxes().get(box).climate();
				for (int candidate = 0; candidate < CANDIDATES; candidate++) {
					if (shiftsIntoShatteredErosion(climateBox, climate[cell][candidate])) {
						continue;
					}
					double shift = shift(climateBox, climate[cell][candidate]);
					// The slope only adds to the shift, so a candidate that cannot improve any level needs no surface height.
					if (!improvesAny(levels, byLevel, shift)) {
						continue;
					}
					double terrainCost = shift == 0.0 ? 0.0 : shift + slopeCost(climateBox, cell, candidate);
					for (int level = 0; level < TemperatureLevels.COUNT; level++) {
						if (levels[level] != null && (byLevel[level] == null || terrainCost < byLevel[level].terrainCost())) {
							byLevel[level] = new Fit(candidate, levels[level], level, terrainCost, terrainCost + climateField.cost(cell, level));
						}
					}
				}
			}
		}
		return fits;
	}

	/** Whether a fit with this terrain cost would be better at any level the box reaches into. */
	private static boolean improvesAny(TargetBox[] levels, Fit[] fits, double cost) {
		for (int level = 0; level < TemperatureLevels.COUNT; level++) {
			if (levels[level] != null && (fits[level] == null || cost < fits[level].terrainCost())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Erosion band 5 lifts windswept terrain where the weirdness is high; shifted into it, that terrain would stand in the
	 * cell's core like a column. Its biomes take cells only where the band lies naturally.
	 */
	private static boolean shiftsIntoShatteredErosion(ClimateBox box, float[] values) {
		float erosion = values[ClimateParameter.EROSION.ordinal()];
		ClimateRange band = ClimateRange.SHATTERED_EROSION;
		return !band.contains(erosion) && band.contains(erosion + box.erosion().shiftInto(erosion));
	}

	/** The summed shift that moves the terrain-shaping values into the box. */
	private static double shift(ClimateBox box, float[] values) {
		double shift = 0.0;
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			shift += Math.abs(box.get(parameter).shiftInto(values[parameter.ordinal()]));
		}
		return shift;
	}

	/** The slope the shift into the box gives the surface across the core's fade, beyond {@link #FREE_SLOPE}. */
	private double slopeCost(ClimateBox box, int cell, int candidate) {
		float[] shifted = climate[cell][candidate].clone();
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			shifted[parameter.ordinal()] += box.get(parameter).shiftInto(shifted[parameter.ordinal()]);
		}
		double change = Math.abs(surfaceHeight(shifted, stretch[cell][candidate]) - heights[cell][candidate]);
		return Math.max(0.0, change / coreFadeBlocks - FREE_SLOPE);
	}

	/**
	 * The surface biome at every sample of the cell and of its shore, if the target were placed there: temperature and
	 * humidity clamped into its box, the terrain shifted around its feature point as in the world.
	 */
	private int[] surfaceOf(int cell, Fit fit) {
		return surfaces.computeIfAbsent(new SurfaceKey(cell, fit.candidate(), fit.box()), key -> computeSurface(cell, fit));
	}

	private int[] computeSurface(int cell, Fit fit) {
		ClimateBox box = fit.box().climate();
		int region = fit.box().region();
		float[] feature = climate[cell][fit.candidate()];
		float[] values = new float[ClimateParameter.COUNT];
		List<float[]> shore = shoreSamples.get(cell);
		int[] biomes = new int[CANDIDATES + shore.size()];
		for (int sample = 0; sample < CANDIDATES; sample++) {
			double distance = Math.hypot(candidateOffsetX[cell][sample] - candidateOffsetX[cell][fit.candidate()],
					candidateOffsetZ[cell][sample] - candidateOffsetZ[cell][fit.candidate()]);
			double strength = BiomeLayout.coreStrength(distance, cellSize);
			for (ClimateParameter parameter : ClimateParameter.values()) {
				int index = parameter.ordinal();
				ClimateRange range = box.get(parameter);
				values[index] = parameter.shapesTerrain()
						? (float) (climate[cell][sample][index] + strength * range.shiftInto(feature[index]))
						: range.clamp(climate[cell][sample][index]);
			}
			int w = ClimateParameter.WEIRDNESS.ordinal();
			values[w] = ValleyNarrowing.narrow(values[w], stretch[cell][sample]);
			biomes[sample] = tally.index(surfaceBiomes.biomeAt(region, values));
		}
		for (int sample = 0; sample < shore.size(); sample++) {
			float[] shoreValues = shore.get(sample);
			for (ClimateParameter parameter : ClimateParameter.values()) {
				int index = parameter.ordinal();
				values[index] = parameter.shapesTerrain() ? shoreValues[index] : box.get(parameter).clamp(shoreValues[index]);
			}
			biomes[CANDIDATES + sample] = tally.index(surfaceBiomes.biomeAt(region, values));
		}
		return biomes;
	}

	/** Surface samples per biome of the cells assigned so far. Targets are registered first, so their indices come first. */
	private static final class SurfaceTally {
		private final Map<String, Integer> indices = new HashMap<>();
		private final List<String> biomes = new ArrayList<>();
		private int[] samples = new int[64];

		int index(String biome) {
			return indices.computeIfAbsent(biome, key -> {
				biomes.add(key);
				return biomes.size() - 1;
			});
		}

		void add(int biome) {
			if (biome >= samples.length) {
				samples = Arrays.copyOf(samples, Math.max(biome + 1, samples.length * 2));
			}
			samples[biome]++;
		}

		int samples(int biome) {
			return biome < samples.length ? samples[biome] : 0;
		}

		Map<String, Double> shares(int totalSamples) {
			Map<String, Double> shares = new LinkedHashMap<>();
			IntStream.range(0, biomes.size())
					.filter(biome -> samples(biome) > 0)
					.boxed()
					.sorted(Comparator.comparingInt(this::samples).reversed())
					.forEach(biome -> shares.put(biomes.get(biome), (double) samples(biome) / Math.max(1, totalSamples)));
			return shares;
		}
	}
}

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
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * Decides which island cell gets which target and where its feature point lies: where the vanilla terrain nearly fits, by weight, and
 * with neighbouring cells of similar temperature. Details: docs/agents/biome-layout.md.
 */
final class BiomePlacer {
	/** The box is narrowed to one temperature level. */
	record CellTarget(BiomeTarget target, TargetBox box, int level, double featureOffsetX, double featureOffsetZ, float[] terrainShift,
			TerrainBorders.Landscape landscape) {
	}

	/**
	 * @param cells                the target of each island cell
	 * @param surfaceShares        estimated share of the surface per biome, largest first
	 * @param temperatureConflicts cells that had to take a level too far from a neighbour's
	 * @param unfittingGuarantees  guaranteed targets without a cell, as no free one fit their terrain
	 */
	record Assignment(CellTarget[] cells, Map<String, Double> surfaceShares, int temperatureConflicts, List<BiomeTarget> unfittingGuarantees) {
	}

	/** From this version on, cells are filled outwards from the assigned ones and prefer their neighbours' targets. */
	static final int GROUPED_CELLS_SINCE_WORLDGEN_VERSION = 1;
	/** Per cell; the best fitting one becomes the feature point. They also sample the cell's surface. */
	private static final int CANDIDATES = 16;
	/** Terrain cost below which a cell counts as a natural spot for a target. */
	private static final double NATURAL_FIT = 0.1;
	/** Terrain cost beyond which a required target gets no cell, and a cell is filled with another target. */
	static final double MAX_GUARANTEED_SHIFT = 0.15;
	/** Cheapest targets per cell whose surface is estimated. */
	private static final int FILL_CANDIDATES = 10;
	/** Above the cheapest target, so weights cannot force unfitting terrain. */
	private static final double MAX_EXTRA_FILL_COST = 0.3;
	/** How much extra cost outweighs making up a missing share, where 1 is a whole cell of a biome that has none yet. */
	private static final double FILL_COST_PENALTY = 3.0;
	/** Score for a target that all assigned neighbours in the same landscape have and that still misses part of its share, on the same scale. */
	private static final double NEIGHBOUR_BONUS = 1.0;
	/** Beyond this many times its share too much, a biome counts no further against a target. */
	private static final double MAX_EXCESS = 3.0;
	/** Slope across the core's fade that a shift may cause for free; each further block per block costs as much as a shift of 1. */
	private static final double FREE_SLOPE = 0.5;

	/**
	 * The best candidate at one temperature level; {@code terrainCost} is the shift plus its {@link #slopeCost}, {@code cost} adds that of
	 * the climate field.
	 */
	private record Fit(Candidate candidate, TargetBox box, int level, double terrainCost, double cost) {
	}

	private record Option<K>(K key, Fit fit) {
	}

	/**
	 * A possible feature point of an island cell.
	 *
	 * @param offsetX   from the cell's western edge
	 * @param offsetZ   from the cell's northern edge
	 * @param climate   normalized vanilla values by parameter ordinal
	 * @param stretch   valley narrowing, which applies after the shift
	 * @param height    surface height before any shift
	 * @param landscape see {@link TerrainBorders}
	 */
	private record Candidate(double offsetX, double offsetZ, float[] climate, float stretch, float height,
			TerrainBorders.Landscape landscape) {
	}

	private record SurfaceKey(Candidate candidate, TargetBox box, boolean windswept) {
	}

	private final List<Integer> cells;
	private final double cellSize;
	/** Per island cell. */
	private final Candidate[][] candidates;
	private final SurfaceHeight surface;
	private final double coreFadeBlocks;
	private final ClimateField climateField;
	/** Land outside the island cells per nearest island cell; it has no terrain shift. */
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

	/** {@code terrain} is normalized and read at the window; {@code groupCells} see {@link #GROUPED_CELLS_SINCE_WORLDGEN_VERSION}. */
	BiomePlacer(CellGrid grid, List<Integer> islandCells, TerrainModel terrain, ValleyNarrowing valleys, TerrainBorders borders, IslandShape shape,
			BiomeLookup surfaceBiomes, ClimateLayout climateLayout, boolean groupCells, Random random) {
		this.groupCells = groupCells;
		this.cells = List.copyOf(islandCells);
		this.cellSize = grid.cellSize();
		this.surfaceBiomes = surfaceBiomes;
		this.surface = terrain.surface();
		this.coreFadeBlocks = BiomeLayout.coreFadeBlocks(cellSize);
		this.candidates = new Candidate[cells.size()][CANDIDATES];
		for (int i = 0; i < cells.size(); i++) {
			double minX = grid.x(cells.get(i), 0.0);
			double minZ = grid.z(cells.get(i), 0.0);
			for (int candidate = 0; candidate < CANDIDATES; candidate++) {
				double offsetX = CellGrid.featureOffset(random, cellSize);
				double offsetZ = CellGrid.featureOffset(random, cellSize);
				float[] climate = terrain.climate().sampleAll(minX + offsetX, minZ + offsetZ);
				float stretch = valleys.stretch(minX + offsetX, minZ + offsetZ);
				candidates[i][candidate] = new Candidate(offsetX, offsetZ, climate, stretch, surfaceHeight(climate, stretch),
						borders.at(minX + offsetX, minZ + offsetZ));
			}
		}
		this.climateField = ClimateField.of(grid, cells, climateLayout, meanHeights(candidates), random);
		IslandCells islandGrid = new IslandCells(grid, cells, shape);
		this.neighbours = islandGrid.neighbours();
		this.shoreSamples = islandGrid.shoreSamples(terrain.climate(), valleys, CANDIDATES, random);
		this.totalSamples = cells.size() * CANDIDATES + shoreSamples.stream().mapToInt(List::size).sum();
	}

	private float surfaceHeight(float[] values, float valleyStretch) {
		return surface.blocks(values[ClimateParameter.CONTINENTALNESS.ordinal()], values[ClimateParameter.EROSION.ordinal()],
				ValleyNarrowing.narrow(values[ClimateParameter.WEIRDNESS.ordinal()], valleyStretch));
	}

	private static double[] meanHeights(Candidate[][] candidates) {
		double[] means = new double[candidates.length];
		for (int cell = 0; cell < candidates.length; cell++) {
			for (Candidate candidate : candidates[cell]) {
				means[cell] += candidate.height() / CANDIDATES;
			}
		}
		return means;
	}

	/**
	 * Guaranteed targets first, rarest terrain first; the other cells go to the target missing most. {@code standardScale} is a factor on
	 * the weights of standard targets.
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
	 * Ring by ring outwards from the assigned cells, so that biomes grow; cells out of reach follow, each starting a ring of its own. In
	 * random order without {@link #groupCells}.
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

	/** By weight. Random targets below one cell appear by chance, with that share as the probability. */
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

	/** Takes the fitting cell the target itself covers most of, less its extra cost. False if no cell is free. */
	private boolean placeGuaranteed(CellTarget[] assigned, BiomeTarget target) {
		List<Integer> free = IntStream.range(0, cells.size()).filter(cell -> assigned[cell] == null).boxed().toList();
		if (free.isEmpty()) {
			return false;
		}
		List<Option<Integer>> options = options(free, cell -> fitBesideNeighbours(target, cell, assigned), cell -> fitAtAnyLevel(target, cell));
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
	 * Whether a biome forms a large area depends on its cell's terrain. The share of the shore does not count, so the large cells at the
	 * coast are not preferred.
	 */
	private Option<Integer> largestOwnSurface(BiomeTarget target, List<Option<Integer>> options) {
		int own = tally.index(target.biome());
		double lowestCost = options.stream().mapToDouble(option -> option.fit().cost()).min().orElseThrow();
		return highest(options, option -> {
			int[] surface = surfaceOf(option.key(), target, option.fit());
			long ownSamples = IntStream.range(0, CANDIDATES).filter(sample -> surface[sample] == own).count();
			return (double) ownSamples / CANDIDATES - FILL_COST_PENALTY * (option.fit().cost() - lowestCost);
		});
	}

	/** The first one on a tie. */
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
	 * At the levels the neighbours allow, or at any if none does, so that every cell gets a target. Empty only where no terrain suits, see
	 * {@link #shiftsIntoShatteredErosion}.
	 */
	private <K> List<Option<K>> options(List<K> keys, Function<K, Fit> besideNeighbours, Function<K, Fit> atAnyLevel) {
		List<Option<K>> options = fittingOptions(keys, besideNeighbours);
		if (options.isEmpty() && !keys.isEmpty()) {
			temperatureConflicts++;
			return fittingOptions(keys, atAnyLevel);
		}
		return options;
	}

	private static <K> List<Option<K>> fittingOptions(List<K> keys, Function<K, Fit> fitOf) {
		return keys.stream().map(key -> new Option<>(key, fitOf.apply(key))).filter(option -> option.fit() != null).toList();
	}

	private void fill(CellTarget[] assigned, List<BiomeTarget> targets, int cell, double[] desiredSamples) {
		List<Option<BiomeTarget>> options = options(targets, target -> fitBesideNeighbours(target, cell, assigned), target -> fitAtAnyLevel(target, cell));
		if (options.isEmpty()) {
			return; // the nearest cell with a target takes over
		}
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

	/** The one whose estimated surface makes up most for the shares still missing, with {@link #neighbourBonus}. */
	private Option<BiomeTarget> bestBySurface(List<Option<BiomeTarget>> options, int cell, CellTarget[] assigned, double[] desiredSamples) {
		List<Option<BiomeTarget>> cheapestFirst = options.stream()
				.sorted(Comparator.comparingDouble(option -> option.fit().cost()))
				.limit(FILL_CANDIDATES)
				.toList();
		double lowestCost = cheapestFirst.getFirst().fit().cost();
		List<Option<BiomeTarget>> affordable = cheapestFirst.stream()
				.takeWhile(option -> option.fit().cost() - lowestCost <= MAX_EXTRA_FILL_COST)
				.toList();
		return highest(affordable, option -> surfaceScore(surfaceOf(cell, option.key(), option.fit()), desiredSamples)
				+ neighbourBonus(option, cell, assigned, desiredSamples)
				- FILL_COST_PENALTY * (option.fit().cost() - lowestCost));
	}

	/**
	 * By the share of neighbours in the same landscape with the target, only while its biome misses part of its share: groups cells without
	 * growing a biome beyond its weight.
	 */
	private double neighbourBonus(Option<BiomeTarget> option, int cell, CellTarget[] assigned, double[] desiredSamples) {
		if (!groupCells || missingShare(tally.index(option.key().biome()), desiredSamples) <= 0.0) {
			return 0.0;
		}
		int withTarget = 0;
		int withAny = 0;
		for (int neighbour : neighbours[cell]) {
			if (assigned[neighbour] != null && assigned[neighbour].landscape().equals(option.fit().candidate().landscape())) {
				withAny++;
				withTarget += assigned[neighbour].target() == option.key() ? 1 : 0;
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

	/** 1 while the biome is missing completely, down to -{@link #MAX_EXCESS}; 0 for biomes without a share. */
	private double missingShare(int biome, double[] desiredSamples) {
		if (biome >= desiredSamples.length || desiredSamples[biome] <= 0.0) {
			return 0.0;
		}
		return Math.clamp((desiredSamples[biome] - tally.samples(biome)) / desiredSamples[biome], -MAX_EXCESS, 1.0);
	}

	private void place(CellTarget[] assigned, BiomeTarget target, int cell, Fit fit) {
		float[] values = fit.candidate().climate();
		float[] shift = new float[values.length];
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			shift[parameter.ordinal()] = fit.box().climate().get(parameter).shiftInto(values[parameter.ordinal()]);
		}
		assigned[cell] = new CellTarget(target, fit.box(), fit.level(), fit.candidate().offsetX(), fit.candidate().offsetZ(), shift,
				fit.candidate().landscape());
		placedTargets.add(target);
		for (int biome : surfaceOf(cell, target, fit)) {
			tally.add(biome);
		}
	}

	/** Within {@link TemperatureLevels#MAX_STEP} of every assigned neighbour. */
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

	/** Almost without a shift. */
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

	/** The best fit per cell and level. The terrain cost of a box is computed once for all its levels, and boxes are skipped once those fit perfectly. */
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
				for (Candidate candidate : candidates[cell]) {
					if (shiftsIntoShatteredErosion(climateBox, candidate.climate())) {
						continue;
					}
					double shift = shift(climateBox, candidate.climate());
					// The slope only adds to the shift, so a candidate that cannot improve any level needs no surface height.
					if (!improvesAny(levels, byLevel, shift)) {
						continue;
					}
					double terrainCost = shift == 0.0 ? 0.0 : shift + slopeCost(climateBox, candidate);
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

	private static boolean improvesAny(TargetBox[] levels, Fit[] fits, double cost) {
		for (int level = 0; level < TemperatureLevels.COUNT; level++) {
			if (levels[level] != null && (fits[level] == null || cost < fits[level].terrainCost())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Erosion band 5 lifts windswept terrain; shifted into it, that would stand in the cell's core like a column. Its biomes take cells
	 * only where the band lies naturally.
	 */
	private static boolean shiftsIntoShatteredErosion(ClimateBox box, float[] values) {
		float erosion = values[ClimateParameter.EROSION.ordinal()];
		ClimateRange band = ClimateRange.SHATTERED_EROSION;
		return !band.contains(erosion) && band.contains(erosion + box.erosion().shiftInto(erosion));
	}

	/** Summed over the terrain-shaping parameters. */
	private static double shift(ClimateBox box, float[] values) {
		double shift = 0.0;
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			shift += Math.abs(box.get(parameter).shiftInto(values[parameter.ordinal()]));
		}
		return shift;
	}

	/** Beyond {@link #FREE_SLOPE}, across the core's fade. */
	private double slopeCost(ClimateBox box, Candidate candidate) {
		float[] shifted = candidate.climate().clone();
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			shifted[parameter.ordinal()] += box.get(parameter).shiftInto(shifted[parameter.ordinal()]);
		}
		double change = Math.abs(surfaceHeight(shifted, candidate.stretch()) - candidate.height());
		return Math.max(0.0, change / coreFadeBlocks - FREE_SLOPE);
	}

	/** The biome at every sample of the cell and its shore if the target were placed there, as the world would choose it. */
	private int[] surfaceOf(int cell, BiomeTarget target, Fit fit) {
		boolean windswept = target.windswept();
		return surfaces.computeIfAbsent(new SurfaceKey(fit.candidate(), fit.box(), windswept), key -> computeSurface(cell, fit, windswept));
	}

	private int[] computeSurface(int cell, Fit fit, boolean windswept) {
		List<float[]> shore = shoreSamples.get(cell);
		int[] biomes = new int[CANDIDATES + shore.size()];
		int sample = 0;
		for (Candidate at : candidates[cell]) {
			double distance = Math.hypot(at.offsetX() - fit.candidate().offsetX(), at.offsetZ() - fit.candidate().offsetZ());
			biomes[sample++] = surfaceBiome(fit, at.climate(), BiomeLayout.coreStrength(distance, cellSize), at.stretch(), windswept);
		}
		for (float[] climate : shore) {
			biomes[sample++] = surfaceBiome(fit, climate, 0.0, 1.0F, windswept);
		}
		return biomes;
	}

	/** {@code strength}: how strongly the terrain shift applies here. */
	private int surfaceBiome(Fit fit, float[] climate, double strength, float valleyStretch, boolean windswept) {
		float[] feature = fit.candidate().climate();
		float[] values = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			int index = parameter.ordinal();
			ClimateRange range = fit.box().climate().get(parameter);
			values[index] = parameter.shapesTerrain()
					? (float) (climate[index] + strength * range.shiftInto(feature[index]))
					: range.clamp(climate[index]);
		}
		int w = ClimateParameter.WEIRDNESS.ordinal();
		values[w] = ValleyNarrowing.narrow(values[w], valleyStretch);
		int region = fit.box().region();
		return tally.index(windswept ? surfaceBiomes.biomeAt(region, values) : surfaceBiomes.biomeOutsideWindswept(region, values));
	}

	/** Surface samples per biome. Targets are registered first, so their indices come first. */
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

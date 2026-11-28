package de.madbyte.finisterra.worldgen.biome;

import static de.madbyte.finisterra.worldgen.Interpolation.lerp;
import static de.madbyte.finisterra.worldgen.Interpolation.smoothstep;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.worldgen.TileableNoise;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The biome layout of a world: jittered, wrapping cells, and a target biome for every cell on the island. Temperature and
 * humidity follow the nearest island cell (the sea follows {@link OceanClimate}); the terrain-shaping parameters are
 * normalized and shifted around each cell's feature point, so the target forms there. Near the seam the climate is
 * neutral. Details: docs/agents/biome-layout.md.
 */
public final class BiomeLayout {
	/** What the settings decide about the layout. */
	/** @param bottomCaveSpot whether bottom cave biomes always get a spot, so that ancient cities have room (see {@link CaveSpots}) */
	public record Config(int cellSizeBlocks, ClimateLayout climateLayout, Mountains mountains, InlandWater inlandWater, BiomeVariety biomeVariety,
			boolean bottomCaveSpot) {
	}

	/** A target cell with its feature point in world coordinates and the summed terrain shift there. */
	public record Placement(String biome, int region, double x, double z, double terrainShift) {
	}

	/**
	 * Everything about a column's position relative to the cells, computed once per column.
	 *
	 * @param terrainCell cell whose terrain shift applies
	 * @param climateCell island cell whose temperature and humidity apply, at a displaced position (curved borders); -1
	 *                    without island cells
	 * @param oceanShare  how much temperature and humidity follow the smoothed ocean field instead of the cells
	 * @param oceanU      position in the ocean field, displaced so that its contours meander
	 * @param continentalnessRaise how much a large depression inland is raised, see {@link InlandDepressions}
	 * @param valleyStretch        how much the weirdness is stretched away from 0, see {@link ValleyNarrowing}
	 */
	public record CellLookup(int terrainCell, int climateCell, double terrainStrength, double oceanShare, double oceanU, double oceanV,
			double seamFactor, float continentalnessRaise, float valleyStretch) {
	}

	private static final int MIN_CELL_SIZE_BLOCKS = 64;
	/** Grid spacing at which island cells are tested against the coast. */
	private static final double LAND_TEST_SPACING = 16.0;
	/** The terrain is fully shifted only close to the feature point and fades out over most of the cell. */
	private static final double CORE_SHARE = 0.08;
	private static final double CORE_FADE_SHARE = 0.37;
	/** Fade towards the border between two cells, so neighbouring cores never meet abruptly. */
	private static final double CORE_BORDER_SHARE = 0.25;
	/** Terrain strength from which biomes are chosen with the full shift, see {@link #biomeShiftCorrection}. */
	private static final double BIOME_SHIFT_STEP = 0.5;
	/** The core radius varies around each feature point by up to this share, so core areas are not round. */
	private static final double CORE_IRREGULARITY = 0.45;
	private static final int[] CORE_HARMONICS = {2, 3, 4};
	/** Cell borders are displaced by up to this share of the cell size; the finer layer bends them along their length. */
	private static final double BORDER_WARP_SHARE = 1.0;
	private static final double BORDER_WARP_WAVELENGTH_CELLS = 1.5;
	private static final double FINE_BORDER_WARP_SHARE = 0.35;
	private static final double FINE_BORDER_WARP_WAVELENGTH_CELLS = 0.5;
	/** Feature points are not displaced, so cell cores keep their target climate; the displacement fades in over this share. */
	private static final double WARP_FADE_SHARE = 0.4;
	/** Displacement of the ocean field, so that its contours meander instead of following the cell grid. */
	private static final double OCEAN_WARP_SHARE = 1.2;
	private static final double OCEAN_WARP_WAVELENGTH_CELLS = 2.0;
	/** Shares of the ocean margin: where the fade to the neutral seam climate starts, how much that varies, how wide it is. */
	private static final double SEAM_FADE_START_SHARE = 0.35;
	private static final double SEAM_FADE_VARIATION_SHARE = 0.15;
	private static final double FINE_SEAM_FADE_VARIATION_SHARE = 0.1;
	private static final double SEAM_FADE_WIDTH_SHARE = 0.4;
	private static final double MIN_SEAM_FADE_START_SHARE = 0.1;
	private static final double MAX_SEAM_FADE_START_SHARE = 0.6;
	/** Temperature and humidity at the seam, those of {@code deep_ocean}. */
	private static final float SEAM_CLIMATE = 0.0F;
	private static final long CORE_SHAPE_SALT = 0x5DEECE66DL;
	private static final long WARP_SALT = 0x2545F4914F6CDD1DL;
	private static final long GUARANTEE_SALT = 0x6A11DL;

	private final CellGrid grid;
	private final IslandShape shape;
	private final double halfSize;
	private final double marginBlocks;
	private final BiomeTarget[] targets;
	private final ClimateBox[] boxes;
	private final int[] regions;
	private final float[][] terrainShifts;
	private final int[][] islandCandidates;
	private final double[][] coreAmplitudes;
	private final double[][] corePhases;
	private final OceanClimate ocean;
	private final TerrainNormalization normalization;
	private final InlandDepressions depressions;
	private final ValleyNarrowing valleys;
	private final TerrainWindow window;
	private final TileableNoise oceanWarpX;
	private final TileableNoise oceanWarpZ;
	private final TileableNoise borderWarpX;
	private final TileableNoise borderWarpZ;
	private final TileableNoise fineBorderWarpX;
	private final TileableNoise fineBorderWarpZ;
	private final Statistics statistics;
	/** Set once in {@link #create}: placing the spots reads the finished layout. */
	private CaveSpots caveSpots = CaveSpots.NONE;
	/**
	 * The last lookups per thread, so the climate parameters of a column and its biome share one cell search; holds no
	 * reference back to the layout.
	 */
	private final ThreadLocal<LookupCache> lookups = ThreadLocal.withInitial(LookupCache::new);

	/** How well the placement went, for logs and commands. */
	private record Statistics(int guaranteed, int unplaced, int temperatureConflicts, List<String> unfittingGuarantees,
			Map<String, Double> surfaceShares, Set<String> leftOut) {
	}

	private static final class LookupCache {
		private static final int SIZE = 256;
		private final double[] x = new double[SIZE];
		private final double[] z = new double[SIZE];
		private final CellLookup[] lookup = new CellLookup[SIZE];
	}

	/** The corrections of the terrain-shaping parameters before the cell shifts, in the order they apply. */
	private record TerrainShaping(TerrainWindow window, TerrainNormalization normalization, InlandDepressions depressions,
			ValleyNarrowing valleys) {
	}

	private BiomeLayout(CellGrid grid, IslandShape shape, BiomePlacer.CellTarget[] assigned, List<Integer> islandCells, TerrainShaping shaping,
			Statistics statistics, long seed) {
		this.grid = grid;
		this.shape = shape;
		this.halfSize = grid.worldSize() / 2.0;
		this.marginBlocks = shape.geometry().marginBlocks();
		this.window = shaping.window();
		this.normalization = shaping.normalization();
		this.depressions = shaping.depressions();
		this.valleys = shaping.valleys();
		this.statistics = statistics;
		int cellCount = grid.cellCount();
		this.targets = new BiomeTarget[cellCount];
		this.boxes = new ClimateBox[cellCount];
		this.regions = new int[cellCount];
		this.terrainShifts = new float[cellCount][];
		for (int i = 0; i < islandCells.size(); i++) {
			BiomePlacer.CellTarget target = assigned[i];
			if (target != null) {
				int cell = islandCells.get(i);
				targets[cell] = target.target();
				boxes[cell] = target.box().climate();
				regions[cell] = target.box().region();
				terrainShifts[cell] = target.terrainShift();
			}
		}
		this.islandCandidates = grid.islandCandidates(cell -> targets[cell] != null, 0.0);
		this.ocean = OceanClimate.of(grid.cellsPerAxis(), grid.cellSize(), boxes);
		Random coreRandom = new Random(seed ^ CORE_SHAPE_SALT);
		this.coreAmplitudes = new double[cellCount][CORE_HARMONICS.length];
		this.corePhases = new double[cellCount][CORE_HARMONICS.length];
		for (int cell = 0; cell < cellCount; cell++) {
			double total = 0.0;
			for (int i = 0; i < CORE_HARMONICS.length; i++) {
				coreAmplitudes[cell][i] = (0.4 + 0.6 * coreRandom.nextDouble()) / (i + 1);
				corePhases[cell][i] = coreRandom.nextDouble() * 2.0 * Math.PI;
				total += coreAmplitudes[cell][i];
			}
			for (int i = 0; i < CORE_HARMONICS.length; i++) {
				coreAmplitudes[cell][i] *= CORE_IRREGULARITY / total;
			}
		}
		Random warpRandom = new Random(seed ^ WARP_SALT);
		double size = grid.worldSize();
		double cellSize = grid.cellSize();
		this.oceanWarpX = new TileableNoise(warpRandom.nextLong(), OCEAN_WARP_WAVELENGTH_CELLS * cellSize, size);
		this.oceanWarpZ = new TileableNoise(warpRandom.nextLong(), OCEAN_WARP_WAVELENGTH_CELLS * cellSize, size);
		this.borderWarpX = new TileableNoise(warpRandom.nextLong(), BORDER_WARP_WAVELENGTH_CELLS * cellSize, size);
		this.borderWarpZ = new TileableNoise(warpRandom.nextLong(), BORDER_WARP_WAVELENGTH_CELLS * cellSize, size);
		this.fineBorderWarpX = new TileableNoise(warpRandom.nextLong(), FINE_BORDER_WARP_WAVELENGTH_CELLS * cellSize, size);
		this.fineBorderWarpZ = new TileableNoise(warpRandom.nextLong(), FINE_BORDER_WARP_WAVELENGTH_CELLS * cellSize, size);
	}

	/**
	 * @param targets ordered by tier and priority, surface biomes only
	 * @param caves   cave biomes, which get spots where vanilla forms too little of them (see {@link CaveSpots})
	 * @param vanilla the vanilla terrain of the world (continentalness with the land bias), so targets go where they fit
	 * @param lookup  the world's biome lookup, so the weights apply to the surface the biomes really cover
	 */
	public static BiomeLayout create(IslandShape shape, Config config, List<BiomeTarget> targets, List<CaveTarget> caves, TerrainModel vanilla,
			BiomeLookup lookup, long seed) {
		Random random = new Random(seed);
		long requiredCount = targets.stream().filter(target -> target.tier() == BiomeTier.REQUIRED).count();
		int worldSize = 2 * shape.geometry().halfSize();
		int cellsPerAxis = cellsPerAxis(shape, worldSize, config.cellSizeBlocks(), requiredCount);
		CellGrid grid = CellGrid.random(cellsPerAxis, (double) worldSize / cellsPerAxis, random);
		List<Integer> islandCells = islandCells(grid, shape);
		double landHalfWidth = shape.sureLandHalfWidth();
		TerrainWindow window = TerrainWindow.find(vanilla.climate(), landHalfWidth);
		TerrainSampler windowed = window.applyTo(vanilla.climate());
		TerrainNormalization normalization = TerrainNormalization.measure(windowed, landHalfWidth, config.mountains().erosionShift());
		TerrainSampler normalized = normalization.applyTo(windowed);
		InlandDepressions depressions = InlandDepressions.measure(normalized, shape, config.inlandWater().depressionsBelow());
		ValleyNarrowing valleys = ValleyNarrowing.measure(normalized, worldSize, config.inlandWater().valleyGradient());
		TerrainModel terrain = new TerrainModel(depressions.applyTo(normalized), vanilla.surface());
		BiomePlacer placer = new BiomePlacer(grid, islandCells, terrain, valleys, shape, lookup, config.climateLayout(), random);
		List<BiomeTarget> guaranteed = GuaranteedTargets.choose(targets, islandCells.size(), config.biomeVariety().cellsPerBiome(),
				placer::fitsNaturally, new Random(seed ^ GUARANTEE_SALT));
		// Standard biomes left out of the draw get no cell; random ones still have their chance.
		List<BiomeTarget> onIsland = targets.stream().filter(target -> target.tier() == BiomeTier.RANDOM || guaranteed.contains(target)).toList();
		Set<String> leftOut = targets.stream().filter(target -> target.tier() == BiomeTier.STANDARD && !guaranteed.contains(target))
				.map(BiomeTarget::biome).collect(Collectors.toUnmodifiableSet());
		// The standard biomes on the island cover the share all of them would have, so the draw does not shift it to required ones.
		double standardScale = standardWeight(targets) / Math.max(1.0, standardWeight(guaranteed));
		BiomePlacer.Assignment assignment = placer.assign(guaranteed, onIsland, Math.max(1.0, standardScale), random);

		int[] placed = IntStream.range(0, islandCells.size()).filter(i -> assignment.cells()[i] != null).toArray();
		CellGrid placedGrid = grid.withFeatures(IntStream.of(placed).map(islandCells::get).toArray(),
				IntStream.of(placed).mapToDouble(i -> assignment.cells()[i].featureOffsetX()).toArray(),
				IntStream.of(placed).mapToDouble(i -> assignment.cells()[i].featureOffsetZ()).toArray());
		Statistics statistics = new Statistics(guaranteed.size(), (int) Math.max(0, requiredCount - islandCells.size()),
				assignment.temperatureConflicts(), assignment.unfittingGuarantees().stream().map(BiomeTarget::biome).toList(),
				assignment.surfaceShares(), leftOut);
		TerrainShaping shaping = new TerrainShaping(window, normalization, depressions, valleys);
		BiomeLayout layout = new BiomeLayout(placedGrid, shape, assignment.cells(), islandCells, shaping, statistics, seed);
		layout.caveSpots = CaveSpots.place(caves, layout, windowed, lookup, config.bottomCaveSpot(), seed);
		return layout;
	}

	private static double standardWeight(List<BiomeTarget> targets) {
		return targets.stream().filter(target -> target.tier() == BiomeTier.STANDARD).mapToDouble(BiomeTarget::weight).sum();
	}

	/** Halves the cell size until every required biome fits onto the island, but not below {@link #MIN_CELL_SIZE_BLOCKS}. */
	private static int cellsPerAxis(IslandShape shape, int worldSize, int cellSizeBlocks, long requiredCount) {
		int cellSize = Math.max(MIN_CELL_SIZE_BLOCKS, cellSizeBlocks);
		while (true) {
			int cellsPerAxis = Math.max(1, Math.round((float) worldSize / cellSize));
			CellGrid grid = CellGrid.random(cellsPerAxis, (double) worldSize / cellsPerAxis, new Random(0));
			if (cellSize <= MIN_CELL_SIZE_BLOCKS || islandCells(grid, shape).size() >= requiredCount) {
				return cellsPerAxis;
			}
			cellSize = Math.max(MIN_CELL_SIZE_BLOCKS, cellSize / 2);
		}
	}

	/** Cells wholly beyond the coast band, whose feature points come from an area clear of the coast. */
	private static List<Integer> islandCells(CellGrid grid, IslandShape shape) {
		double cellSize = grid.cellSize();
		double half = grid.worldSize() / 2.0;
		double featureMargin = cellSize * (1.0 - CellGrid.FEATURE_SPREAD) / 2.0;
		return IntStream.range(0, grid.cellCount()).filter(cell -> {
			double minX = grid.column(cell) * cellSize - half;
			double minZ = grid.row(cell) * cellSize - half;
			// The coast is not convex, so corners alone do not tell.
			return everywhere(minX, minZ, cellSize, shape::isBeyondCoastBand)
					&& everywhere(minX + featureMargin, minZ + featureMargin, cellSize * CellGrid.FEATURE_SPREAD, shape::isClearOfCoast);
		}).boxed().toList();
	}

	private static boolean everywhere(double minX, double minZ, double size, CoordinateTest test) {
		int steps = Math.max(1, (int) Math.ceil(size / LAND_TEST_SPACING));
		for (int i = 0; i <= steps; i++) {
			for (int j = 0; j <= steps; j++) {
				if (!test.holds(minX + size * i / steps, minZ + size * j / steps)) {
					return false;
				}
			}
		}
		return true;
	}

	@FunctionalInterface
	private interface CoordinateTest {
		boolean holds(double x, double z);
	}

	/** Distance over which the terrain shift of a cell fades out around its feature point. */
	static double coreFadeBlocks(double cellSize) {
		return CORE_FADE_SHARE * cellSize;
	}

	/** How strongly the terrain shift of a cell applies at a distance from its feature point, ignoring other cells. */
	static double coreStrength(double distance, double cellSize) {
		return 1.0 - smoothstep((distance - CORE_SHARE * cellSize) / (CORE_FADE_SHARE * cellSize));
	}

	public CellLookup locate(double x, double z) {
		LookupCache cache = lookups.get();
		int hash = (int) Math.floor(x) * 0x9E3779B1 ^ (int) Math.floor(z) * 0x85EBCA77;
		int slot = (hash ^ hash >>> 16) & (LookupCache.SIZE - 1);
		CellLookup cached = cache.lookup[slot];
		if (cached == null || cache.x[slot] != x || cache.z[slot] != z) {
			cached = computeLookup(x, z);
			cache.lookup[slot] = cached;
			cache.x[slot] = x;
			cache.z[slot] = z;
		}
		return cached;
	}

	private CellLookup computeLookup(double x, double z) {
		double size = grid.worldSize();
		double wrappedX = x - size * Math.floor((x + halfSize) / size);
		double wrappedZ = z - size * Math.floor((z + halfSize) / size);
		double u = wrappedX + halfSize;
		double v = wrappedZ + halfSize;
		CellGrid.Nearest nearest = grid.nearest(u, v, cell -> targets[cell] != null);
		// Beyond the edge the wrapped cells would repeat the island's climate as patches in the open ocean.
		boolean inside = wrappedX == x && wrappedZ == z;
		double strength = 0.0;
		if (inside && targets[nearest.first()] != null) {
			double coreDistance = nearest.firstDistance() / coreRadiusScale(nearest.first(), nearest.firstOffsetX(), nearest.firstOffsetZ());
			double borderDistance = nearest.secondDistance() - nearest.firstDistance();
			strength = coreStrength(coreDistance, grid.cellSize()) * smoothstep(borderDistance / (CORE_BORDER_SHARE * grid.cellSize()));
		}
		// The displacement fades out towards island feature points, so cores keep their climate, and it wraps with the world.
		double fade = smoothstep(nearest.islandDistance() / (WARP_FADE_SHARE * grid.cellSize()));
		double warp = BORDER_WARP_SHARE * grid.cellSize() * fade;
		double fineWarp = FINE_BORDER_WARP_SHARE * grid.cellSize() * fade;
		int climateCell = nearestIslandCell(u + warp * signed(borderWarpX, u, v) + fineWarp * signed(fineBorderWarpX, u, v),
				v + warp * signed(borderWarpZ, u, v) + fineWarp * signed(fineBorderWarpZ, u, v));
		// Land keeps the climate of its island cells, so coastal biomes form areas instead of following the ocean field.
		double oceanShare = shape.shoreSeaShare(wrappedX, wrappedZ);
		double oceanWarp = OCEAN_WARP_SHARE * grid.cellSize();
		double oceanU = oceanShare > 0.0 ? u + oceanWarp * signed(oceanWarpX, u, v) : 0.0;
		double oceanV = oceanShare > 0.0 ? v + oceanWarp * signed(oceanWarpZ, u, v) : 0.0;
		double seamFactor = inside ? seamFactor(wrappedX, wrappedZ, u, v) : 1.0;
		float raise = inside ? depressions.raise(wrappedX, wrappedZ) : 0.0F;
		float stretch = inside ? valleys.stretch(wrappedX, wrappedZ) : 1.0F;
		return new CellLookup(nearest.first(), climateCell, strength, oceanShare, oceanU, oceanV, seamFactor, raise, stretch);
	}

	private static double signed(TileableNoise noise, double u, double v) {
		return 2.0 * noise.sample(u, v) - 1.0;
	}

	/** Share of the average core radius of a cell in the direction of an offset from its feature point. */
	private double coreRadiusScale(int cell, double offsetX, double offsetZ) {
		double angle = Math.atan2(offsetZ, offsetX);
		double scale = 1.0;
		for (int i = 0; i < CORE_HARMONICS.length; i++) {
			scale += coreAmplitudes[cell][i] * Math.cos(CORE_HARMONICS[i] * angle + corePhases[cell][i]);
		}
		return scale;
	}

	/**
	 * The nearest island cell; only island cells take part, so their areas reach out to the coast. Borders are hard:
	 * blended temperature and humidity would form thin seams of a third biome.
	 */
	private int nearestIslandCell(double u, double v) {
		int column = Math.floorMod((int) Math.floor(u / grid.cellSize()), grid.cellsPerAxis());
		int row = Math.floorMod((int) Math.floor(v / grid.cellSize()), grid.cellsPerAxis());
		int nearest = -1;
		double nearestDistance = Double.MAX_VALUE;
		for (int cell : islandCandidates[column + row * grid.cellsPerAxis()]) {
			// Across the seam, so positions on either side of it find the same cells.
			double offsetX = grid.wrapOffset(u - grid.featureU(cell));
			double offsetZ = grid.wrapOffset(v - grid.featureV(cell));
			double distance = offsetX * offsetX + offsetZ * offsetZ;
			if (distance < nearestDistance) {
				nearest = cell;
				nearestDistance = distance;
			}
		}
		return nearest;
	}

	/**
	 * 1 at the seam, 0 well inside the margin. Where the fade starts varies with noise, so its contours do not run
	 * parallel to the edge.
	 */
	private double seamFactor(double x, double z, double u, double v) {
		double distanceToEdge = Math.min(halfSize - Math.abs(x), halfSize - Math.abs(z));
		if (distanceToEdge > (MAX_SEAM_FADE_START_SHARE + SEAM_FADE_WIDTH_SHARE) * marginBlocks + 1.0) {
			return 0.0;
		}
		// Transposed, so the variation differs from the border displacement.
		double start = Math.clamp(SEAM_FADE_START_SHARE + SEAM_FADE_VARIATION_SHARE * signed(oceanWarpX, v, u)
				+ FINE_SEAM_FADE_VARIATION_SHARE * signed(fineBorderWarpZ, v, u), MIN_SEAM_FADE_START_SHARE, MAX_SEAM_FADE_START_SHARE);
		return 1.0 - smoothstep((distanceToEdge - start * marginBlocks) / (SEAM_FADE_WIDTH_SHARE * marginBlocks));
	}

	/** A climate parameter after the layout, from its vanilla value read at the {@link #window}. */
	public float climate(ClimateParameter parameter, float vanillaValue, CellLookup cell) {
		if (parameter.shapesTerrain()) {
			float value = normalization.apply(parameter, vanillaValue);
			if (parameter == ClimateParameter.CONTINENTALNESS) {
				value += cell.continentalnessRaise();
			}
			if (cell.terrainStrength() != 0.0) {
				value += (float) (cell.terrainStrength() * terrainShifts[cell.terrainCell()][parameter.ordinal()]);
			}
			return parameter == ClimateParameter.WEIRDNESS ? ValleyNarrowing.narrow(value, cell.valleyStretch()) : value;
		}
		double value = cell.climateCell() < 0 ? vanillaValue : boxes[cell.climateCell()].get(parameter).clamp(vanillaValue);
		if (cell.oceanShare() > 0.0) {
			value = lerp(cell.oceanShare(), value, ocean.rangeAt(parameter, cell.oceanU(), cell.oceanV()).clamp(vanillaValue));
		}
		return (float) lerp(cell.seamFactor(), value, SEAM_CLIMATE);
	}

	/**
	 * Correction of a terrain-shaping parameter for choosing biomes only: the full shift where the terrain is shifted at
	 * least halfway, none elsewhere, so no rings of other biomes form around a core.
	 */
	public float biomeShiftCorrection(ClimateParameter parameter, CellLookup cell) {
		double strength = cell.terrainStrength();
		if (strength == 0.0) {
			return 0.0F;
		}
		double stepped = strength >= BIOME_SHIFT_STEP ? 1.0 : 0.0;
		return (float) ((stepped - strength) * terrainShifts[cell.terrainCell()][parameter.ordinal()]);
	}

	/** The biome region of the island cell whose climate applies; the open sea and the seam stay vanilla. */
	public int region(CellLookup cell) {
		if (cell.oceanShare() >= 1.0 || cell.seamFactor() > 0.0 || cell.climateCell() < 0) {
			return TargetBox.VANILLA_REGION;
		}
		return regions[cell.climateCell()];
	}

	public CaveSpots caveSpots() {
		return caveSpots;
	}

	public IslandShape shape() {
		return shape;
	}

	/** Where the island reads the vanilla climate. */
	public TerrainWindow window() {
		return window;
	}

	public int cellSizeBlocks() {
		return (int) Math.round(grid.cellSize());
	}

	/** Biomes that got a cell for sure: all required ones plus the standard ones that fit. */
	public int guaranteedCount() {
		return statistics.guaranteed();
	}

	/** Required biomes without a cell because the island is too small. */
	public int unplacedCount() {
		return statistics.unplaced();
	}

	/** Cells next to a neighbour more than {@link TemperatureLevels#MAX_STEP} levels away, because no fitting target was left. */
	public int temperatureConflicts() {
		return statistics.temperatureConflicts();
	}

	/** Guaranteed biomes without a cell, because no free cell fit their terrain closely enough. */
	public List<String> unfittingGuarantees() {
		return statistics.unfittingGuarantees();
	}

	/** Standard biomes the island leaves out for room; the world hands their climate to other biomes like disabled ones. */
	public Set<String> leftOutBiomes() {
		return statistics.leftOut();
	}

	/** Estimated share of the island's surface per biome, biomes without cells of their own included. */
	public Map<String, Double> estimatedSurfaceShares() {
		return statistics.surfaceShares();
	}

	public List<Placement> placements() {
		List<Placement> placements = new ArrayList<>();
		for (int cell = 0; cell < targets.length; cell++) {
			if (targets[cell] != null) {
				double shift = 0.0;
				for (float value : terrainShifts[cell]) {
					shift += Math.abs(value);
				}
				placements.add(new Placement(targets[cell].biome(), regions[cell], grid.featureU(cell) - halfSize, grid.featureV(cell) - halfSize,
						shift));
			}
		}
		return placements;
	}

	public Map<String, Integer> cellCounts() {
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (BiomeTarget target : targets) {
			if (target != null) {
				counts.merge(target.biome(), 1, Integer::sum);
			}
		}
		return counts;
	}
}

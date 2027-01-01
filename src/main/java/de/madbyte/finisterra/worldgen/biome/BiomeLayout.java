package de.madbyte.finisterra.worldgen.biome;

import static de.madbyte.finisterra.worldgen.Interpolation.lerp;
import static de.madbyte.finisterra.worldgen.Interpolation.smoothstep;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.SeaClimate;
import de.madbyte.finisterra.worldgen.TileableNoise;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

/**
 * The biome layout of a world: jittered, wrapping cells with a target biome each. Temperature and humidity follow the nearest island
 * cell or {@link OceanClimate}; the terrain is shifted around each cell's feature point, so the target forms there. Details:
 * docs/agents/biome-layout.md.
 */
public final class BiomeLayout {
	/**
	 * What the settings decide about the layout.
	 *
	 * @param cellSizeBlocks   wanted cell size; smaller if the required biomes would not fit
	 * @param climateLayout    where the island is cold and warm
	 * @param seaClimate       how warm the sea is
	 * @param mountains        share of mountains
	 * @param inlandWater      share of lakes and rivers
	 * @param biomeVariety     how many biomes the island shows
	 * @param bottomCaveSpot   whether bottom cave biomes always get a spot, so that ancient cities have room
	 * @param worldgenVersion  older worlds keep the layout they were created with
	 */
	public record Config(int cellSizeBlocks, ClimateLayout climateLayout, SeaClimate seaClimate, Mountains mountains, InlandWater inlandWater,
			BiomeVariety biomeVariety, boolean bottomCaveSpot, int worldgenVersion) {
	}

	/** A target cell with its feature point in world coordinates; {@code terrainShift} is summed over the parameters. */
	public record Placement(String biome, int region, double x, double z, double terrainShift) {
	}

	/**
	 * A column's position relative to the cells, computed once per column.
	 *
	 * @param terrainCell          cell whose terrain shift applies
	 * @param climateCell          island cell whose temperature and humidity apply; -1 without island cells
	 * @param terrainStrength      how strongly the terrain shift applies
	 * @param oceanShare           how much the climate follows the ocean field instead of the cells
	 * @param oceanU               position in the ocean field, displaced so that its contours meander
	 * @param oceanV               likewise
	 * @param seamFactor           1 at the seam, 0 well inside the margin
	 * @param continentalnessRaise see {@link InlandDepressions}
	 * @param valleyStretch        see {@link ValleyNarrowing}
	 * @param coastPosition        see {@link IslandShape#coastPosition(int, int)}
	 * @param shallowSea           see {@link IslandShape#isShallowSea}
	 * @param windswept            how far inside a cell with a windswept target, 0 outside
	 */
	public record CellLookup(int terrainCell, int climateCell, double terrainStrength, double oceanShare, double oceanU, double oceanV,
			double seamFactor, float continentalnessRaise, float valleyStretch, double coastPosition, boolean shallowSea, double windswept) {
	}

	private static final int MIN_CELL_SIZE_BLOCKS = 64;
	/** Grid spacing at which island cells are tested against the coast. */
	private static final double LAND_TEST_SPACING = 16.0;
	/** The terrain is fully shifted only close to the feature point and fades out over most of the cell. */
	private static final double CORE_SHARE = 0.08;
	private static final double CORE_FADE_SHARE = 0.37;
	/** Fade towards the border between two cells, so neighbouring cores never meet abruptly. */
	private static final double CORE_BORDER_SHARE = 0.25;
	/** Distance from the border of a windswept cell over which its rugged terrain fades in. */
	private static final double WINDSWEPT_BORDER_SHARE = 0.25;
	/** Terrain strength from which biomes are chosen with the full shift, see {@link #biomeShiftCorrection}. */
	private static final double BIOME_SHIFT_STEP = 0.5;
	/** The core radius varies by up to this share, so core areas are not round. */
	private static final double CORE_IRREGULARITY = 0.45;
	private static final int[] CORE_HARMONICS = {2, 3, 4};
	/** Of the cell size; the finer layer bends the borders along their length. */
	private static final double BORDER_WARP_SHARE = 1.0;
	private static final double BORDER_WARP_WAVELENGTH_CELLS = 1.5;
	private static final double FINE_BORDER_WARP_SHARE = 0.35;
	private static final double FINE_BORDER_WARP_WAVELENGTH_CELLS = 0.5;
	/** Feature points are not displaced, so cell cores keep their target climate; the displacement fades in over this share. */
	private static final double WARP_FADE_SHARE = 0.4;
	/** Lets the contours of the ocean field meander instead of following the cell grid. */
	private static final double OCEAN_WARP_SHARE = 1.2;
	private static final double OCEAN_WARP_WAVELENGTH_CELLS = 2.0;
	/** Shares of the ocean margin: where the fade to the neutral seam climate starts, how much that varies, how wide it is. */
	private static final double SEAM_FADE_START_SHARE = 0.35;
	private static final double SEAM_FADE_VARIATION_SHARE = 0.19;
	private static final double FINE_SEAM_FADE_VARIATION_SHARE = 0.2;
	private static final double SEAM_FADE_WIDTH_SHARE = 0.4;
	private static final double MIN_SEAM_FADE_START_SHARE = 0.1;
	private static final double MAX_SEAM_FADE_START_SHARE = 0.6;
	/** Temperature and humidity at the seam, those of {@code deep_ocean}. */
	private static final float SEAM_CLIMATE = 0.0F;
	/** Size in blocks of the patches of the sea with the oceans of one biome region. */
	private static final double OCEAN_REGION_WAVELENGTH = 400.0;
	private static final long OCEAN_REGION_SALT = 0x9FB21C651E98DF25L;
	/** With a sea climate of its own: size of the patches in blocks, on small worlds a third of the world. */
	private static final double SEA_PATCH_WAVELENGTH = 450.0;
	private static final double SEA_PATCH_WORLD_SHARE = 1.0 / 3.0;
	/** Brings the noise, which clusters around its mean, up to both ends of the sea's temperature range. */
	private static final double SEA_PATCH_CONTRAST = 1.6;
	/** How much the sea follows the temperature of the coast next to it. */
	private static final double SEA_COAST_SHARE = 0.4;
	private static final long SEA_PATCH_SALT = 0x4CF5AD432745937FL;
	private static final long CORE_SHAPE_SALT = 0x5DEECE66DL;
	private static final long WARP_SALT = 0x2545F4914F6CDD1DL;
	private static final long GUARANTEE_SALT = 0x6A11DL;

	private final long seed;
	private final CellGrid grid;
	private final IslandShape shape;
	private final double halfSize;
	private final double marginBlocks;
	/** Per grid cell, null off the island. */
	private final BiomePlacer.CellTarget[] targets;
	private final int[][] islandCandidates;
	private final TerrainBorders borders;
	/** Per cell, of its feature point. */
	private final TerrainBorders.Landscape[] landscapes;
	private final CoreShapes coreShapes;
	private final OceanClimate ocean;
	private final SeaClimate seaClimate;
	private final TileableNoise seaPatches;
	private final TerrainNormalization normalization;
	private final InlandDepressions depressions;
	private final ValleyNarrowing valleys;
	private final TerrainWindow window;
	private final SurfaceHeight surface;
	private final Warps warps;
	private final Statistics statistics;
	/** Set once in {@link #create}, like the hollows: placing the spots reads the finished layout. */
	private CaveSpots caveSpots = CaveSpots.NONE;
	private List<HollowSpot> hollows = List.of();
	/** The last lookups per thread, so the parameters of a column and its biome share one cell search; holds no reference back to the layout. */
	private final ThreadLocal<LookupCache> lookups = ThreadLocal.withInitial(LookupCache::new);

	/**
	 * How well the placement went, for logs and commands.
	 *
	 * @param guaranteed           number of biomes that got a cell for sure
	 * @param unplaced             required biomes without a cell, as the island is too small
	 * @param temperatureConflicts cells more than {@link TemperatureLevels#MAX_STEP} levels from a neighbour
	 * @param unfittingGuarantees  guaranteed biomes without a cell, as no free one fit their terrain
	 * @param surfaceShares        estimated share of the surface per biome, those without cells included
	 * @param leftOut              biomes without cells: standard ones for room, others for their hollow; their climate goes to other biomes
	 */
	public record Statistics(int guaranteed, int unplaced, int temperatureConflicts, List<String> unfittingGuarantees,
			Map<String, Double> surfaceShares, Set<String> leftOut) {
		static Statistics of(IslandBiomes biomes, long requiredCount, int islandCells, BiomePlacer.Assignment assignment) {
			return new Statistics(biomes.guaranteed().size(), (int) Math.max(0, requiredCount - islandCells), assignment.temperatureConflicts(),
					assignment.unfittingGuarantees().stream().map(BiomeTarget::biome).toList(), assignment.surfaceShares(), biomes.leftOut());
		}

		/** Players are told about these. */
		public List<String> unfittingRequired(FiniteWorldSettings settings) {
			return unfittingGuarantees.stream().filter(biome -> settings.ruleFor(biome).tier() == BiomeTier.REQUIRED).toList();
		}
	}

	/**
	 * All required biomes and the standard ones drawn for the room; random ones still have their chance. {@code standardScale} weights the
	 * standard biomes up to the share all of them would have.
	 */
	private record IslandBiomes(List<BiomeTarget> guaranteed, List<BiomeTarget> onIsland, Set<String> leftOut, double standardScale) {
		static IslandBiomes choose(List<BiomeTarget> targets, int islandCells, BiomeVariety variety, BiomePlacer placer, long seed) {
			List<BiomeTarget> withCells = targets.stream().filter(target -> target.aroundHollow() == null).toList();
			List<BiomeTarget> guaranteed = GuaranteedTargets.choose(withCells, islandCells, variety.cellsPerBiome(), placer::fitsNaturally,
					new Random(seed ^ GUARANTEE_SALT));
			List<BiomeTarget> onIsland = withCells.stream().filter(target -> target.tier() == BiomeTier.RANDOM || guaranteed.contains(target)).toList();
			Set<String> leftOut = targets.stream().filter(target -> target.tier() != BiomeTier.REQUIRED && !onIsland.contains(target))
					.map(BiomeTarget::biome).collect(Collectors.toUnmodifiableSet());
			double standardScale = Math.max(1.0, standardWeight(withCells) / Math.max(1.0, standardWeight(guaranteed)));
			return new IslandBiomes(guaranteed, onIsland, leftOut, standardScale);
		}

		private static double standardWeight(List<BiomeTarget> targets) {
			return targets.stream().filter(target -> target.tier() == BiomeTier.STANDARD).mapToDouble(BiomeTarget::weight).sum();
		}
	}

	private static final class LookupCache {
		private static final int SIZE = 256;
		private final double[] x = new double[SIZE];
		private final double[] z = new double[SIZE];
		private final CellLookup[] lookup = new CellLookup[SIZE];
	}

	/**
	 * Corrections before the cell shifts, in the order they apply: {@code windowed} is vanilla at the window, {@code shaped} the result,
	 * which the placer fits the targets to.
	 */
	private record TerrainShaping(TerrainWindow window, TerrainNormalization normalization, InlandDepressions depressions,
			ValleyNarrowing valleys, TerrainSampler windowed, TerrainModel shaped, TerrainBorders borders) {
		static TerrainShaping measure(TerrainModel vanilla, IslandShape shape, Config config, int worldSize) {
			double landHalfWidth = shape.sureLandHalfWidth();
			TerrainWindow window = TerrainWindow.find(vanilla.climate(), landHalfWidth);
			TerrainSampler windowed = window.applyTo(vanilla.climate());
			TerrainNormalization normalization = TerrainNormalization.measure(windowed, landHalfWidth, config.mountains().erosionShift());
			TerrainSampler normalized = normalization.applyTo(windowed);
			InlandDepressions depressions = InlandDepressions.measure(normalized, shape, config.inlandWater(), config.worldgenVersion());
			ValleyNarrowing valleys = ValleyNarrowing.measure(normalized, worldSize, config.inlandWater().valleyGradient(config.worldgenVersion()));
			TerrainModel shaped = new TerrainModel(depressions.applyTo(normalized), vanilla.surface());
			TerrainBorders borders = config.worldgenVersion() >= TerrainBorders.SINCE_WORLDGEN_VERSION
					? TerrainBorders.measure(shaped, shape, worldSize)
					: TerrainBorders.NONE;
			return new TerrainShaping(window, normalization, depressions, valleys, windowed, shaped, borders);
		}
	}

	private record CoreShapes(double[][] amplitudes, double[][] phases) {
		static CoreShapes random(int cellCount, long seed) {
			Random random = new Random(seed ^ CORE_SHAPE_SALT);
			double[][] amplitudes = new double[cellCount][CORE_HARMONICS.length];
			double[][] phases = new double[cellCount][CORE_HARMONICS.length];
			for (int cell = 0; cell < cellCount; cell++) {
				double total = 0.0;
				for (int i = 0; i < CORE_HARMONICS.length; i++) {
					amplitudes[cell][i] = (0.4 + 0.6 * random.nextDouble()) / (i + 1);
					phases[cell][i] = random.nextDouble() * 2.0 * Math.PI;
					total += amplitudes[cell][i];
				}
				for (int i = 0; i < CORE_HARMONICS.length; i++) {
					amplitudes[cell][i] *= CORE_IRREGULARITY / total;
				}
			}
			return new CoreShapes(amplitudes, phases);
		}

		/** Of the average core radius, in the direction of an offset from the feature point. */
		double radiusScale(int cell, double offsetX, double offsetZ) {
			double angle = Math.atan2(offsetZ, offsetX);
			double scale = 1.0;
			for (int i = 0; i < CORE_HARMONICS.length; i++) {
				scale += amplitudes[cell][i] * Math.cos(CORE_HARMONICS[i] * angle + phases[cell][i]);
			}
			return scale;
		}
	}

	/** All wrap with the world. */
	private record Warps(TileableNoise oceanX, TileableNoise oceanZ, TileableNoise borderX, TileableNoise borderZ, TileableNoise fineBorderX,
			TileableNoise fineBorderZ) {
		static Warps random(long seed, double cellSize, double worldSize) {
			Random random = new Random(seed ^ WARP_SALT);
			double ocean = OCEAN_WARP_WAVELENGTH_CELLS * cellSize;
			double border = BORDER_WARP_WAVELENGTH_CELLS * cellSize;
			double fineBorder = FINE_BORDER_WARP_WAVELENGTH_CELLS * cellSize;
			return new Warps(noise(random, ocean, worldSize), noise(random, ocean, worldSize), noise(random, border, worldSize),
					noise(random, border, worldSize), noise(random, fineBorder, worldSize), noise(random, fineBorder, worldSize));
		}

		private static TileableNoise noise(Random random, double wavelength, double worldSize) {
			return new TileableNoise(random.nextLong(), wavelength, worldSize);
		}
	}

	/** Wrapped into the world, also in grid coordinates (0 at the world's corner). */
	private record Position(double x, double z, double u, double v, boolean inside) {
	}

	private BiomeLayout(CellGrid grid, IslandShape shape, BiomePlacer.CellTarget[] targets, TerrainShaping shaping, Statistics statistics,
			SeaClimate seaClimate, long seed) {
		this.seed = seed;
		this.grid = grid;
		this.shape = shape;
		this.targets = targets;
		this.halfSize = grid.worldSize() / 2.0;
		this.marginBlocks = shape.geometry().marginBlocks();
		this.window = shaping.window();
		this.surface = shaping.shaped().surface();
		this.normalization = shaping.normalization();
		this.depressions = shaping.depressions();
		this.valleys = shaping.valleys();
		this.statistics = statistics;
		this.borders = shaping.borders();
		this.islandCandidates = grid.islandCandidates(cell -> targets[cell] != null, borders.maxDistance() * grid.cellSize());
		this.landscapes = IntStream.range(0, grid.cellCount())
				.mapToObj(cell -> borders.at(grid.featureU(cell) - halfSize, grid.featureV(cell) - halfSize))
				.toArray(TerrainBorders.Landscape[]::new);
		this.ocean = OceanClimate.of(grid, targets);
		this.seaClimate = seaClimate;
		double patchWavelength = Math.min(SEA_PATCH_WAVELENGTH, SEA_PATCH_WORLD_SHARE * grid.worldSize());
		this.seaPatches = new TileableNoise(seed ^ SEA_PATCH_SALT, patchWavelength, grid.worldSize());
		this.coreShapes = CoreShapes.random(grid.cellCount(), seed);
		this.warps = Warps.random(seed, grid.cellSize(), grid.worldSize());
	}

	/**
	 * Creates the layout; targets go where the vanilla terrain fits them.
	 *
	 * @param shape   the island
	 * @param config  the world's settings for the layout
	 * @param targets surface biomes, ordered by tier and priority
	 * @param caves   cave biomes, which get spots where vanilla forms too little of them
	 * @param vanilla the vanilla terrain, continentalness with the land bias
	 * @param lookup  the world's biome lookup, so the weights apply to the surface biomes really cover
	 * @param seed    the world seed
	 */
	public static BiomeLayout create(IslandShape shape, Config config, List<BiomeTarget> targets, List<CaveTarget> caves, TerrainModel vanilla,
			BiomeLookup lookup, long seed) {
		Random random = new Random(seed);
		long requiredCount = targets.stream().filter(target -> target.tier() == BiomeTier.REQUIRED).count();
		int worldSize = 2 * shape.geometry().halfSize();
		int cellsPerAxis = cellsPerAxis(shape, worldSize, config.cellSizeBlocks(), requiredCount);
		CellGrid grid = CellGrid.random(cellsPerAxis, (double) worldSize / cellsPerAxis, random);
		List<Integer> islandCells = islandCells(grid, shape);
		TerrainShaping shaping = TerrainShaping.measure(vanilla, shape, config, worldSize);

		boolean groupCells = config.worldgenVersion() >= BiomePlacer.GROUPED_CELLS_SINCE_WORLDGEN_VERSION;
		BiomePlacer placer = new BiomePlacer(grid, islandCells, shaping.shaped(), shaping.valleys(), shaping.borders(), shape, lookup,
				config.climateLayout(), groupCells, random);
		IslandBiomes biomes = IslandBiomes.choose(targets, islandCells.size(), config.biomeVariety(), placer, seed);
		BiomePlacer.Assignment assignment = placer.assign(biomes.guaranteed(), biomes.onIsland(), biomes.standardScale(), random);

		Statistics statistics = Statistics.of(biomes, requiredCount, islandCells.size(), assignment);
		BiomePlacer.CellTarget[] placed = new BiomePlacer.CellTarget[grid.cellCount()];
		for (int i = 0; i < islandCells.size(); i++) {
			placed[islandCells.get(i)] = assignment.cells()[i];
		}
		BiomeLayout layout = new BiomeLayout(grid.withFeaturesOf(placed), shape, placed, shaping, statistics, config.seaClimate(), seed);
		layout.caveSpots = CaveSpots.place(caves, layout, shaping.windowed(), lookup, config, seed);
		TerrainSampler terrain = shaping.windowed();
		layout.hollows = HollowSpot.place(targets.stream().filter(target -> target.aroundHollow() != null).toList(), layout.halfSize,
				(x, z) -> layout.groundHeight(terrain, x, z), (x, z) -> layout.climateAt(ClimateParameter.TEMPERATURE, terrain, x, z), seed);
		return layout;
	}

	private float groundHeight(TerrainSampler terrain, double x, double z) {
		double coastPosition = locate(x, z).coastPosition();
		return surface.blocks(shape.continentalness(climateAt(ClimateParameter.CONTINENTALNESS, terrain, x, z), coastPosition),
				shape.erosion(climateAt(ClimateParameter.EROSION, terrain, x, z), coastPosition), climateAt(ClimateParameter.WEIRDNESS, terrain, x, z));
	}

	private float climateAt(ClimateParameter parameter, TerrainSampler terrain, double x, double z) {
		return climate(parameter, terrain.sample(parameter, x, z), locate(x, z));
	}

	/** Halves the cells until every required biome fits, but not below {@link #MIN_CELL_SIZE_BLOCKS}. */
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

	/** Wholly beyond the coast band, their feature points clear of the coast. */
	private static List<Integer> islandCells(CellGrid grid, IslandShape shape) {
		double cellSize = grid.cellSize();
		double featureMargin = cellSize * (1.0 - CellGrid.FEATURE_SPREAD) / 2.0;
		return IntStream.range(0, grid.cellCount()).filter(cell -> {
			double minX = grid.x(cell, 0.0);
			double minZ = grid.z(cell, 0.0);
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

	static double coreFadeBlocks(double cellSize) {
		return CORE_FADE_SHARE * cellSize;
	}

	/** Ignores other cells. */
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
		Position at = wrap(x, z);
		CellGrid.Nearest nearest = grid.nearest(at.u(), at.v(), cell -> targets[cell] != null);
		int climateCell = climateCell(at, nearest);
		// Land keeps the climate of its island cells, so coastal biomes form areas instead of following the ocean field.
		double coastPosition = shape.coastPosition(Math.floor(x) + 0.5, Math.floor(z) + 0.5);
		double oceanShare = shape.seaClimateShare(at.x(), at.z(), coastPosition);
		double oceanWarp = OCEAN_WARP_SHARE * grid.cellSize();
		boolean sea = oceanShare > 0.0 || !at.inside();
		double oceanU = sea ? at.u() + oceanWarp * signed(warps.oceanX(), at.u(), at.v()) : 0.0;
		double oceanV = sea ? at.v() + oceanWarp * signed(warps.oceanZ(), at.u(), at.v()) : 0.0;
		boolean shallowSea = shape.isShallowSea(Math.floor(x) + 0.5, Math.floor(z) + 0.5);
		// Beyond the edge the wrapped cells would repeat the island's climate as patches in the open ocean.
		if (!at.inside()) {
			return new CellLookup(nearest.first(), climateCell, 0.0, oceanShare, oceanU, oceanV, 1.0, 0.0F, 1.0F, coastPosition, shallowSea, 0.0);
		}
		double windswept = isWindswept(nearest.first())
				? smoothstep((nearest.secondDistance() - nearest.firstDistance()) / (WINDSWEPT_BORDER_SHARE * grid.cellSize()))
				: 0.0;
		return new CellLookup(nearest.first(), climateCell, terrainStrength(nearest), oceanShare, oceanU, oceanV, seamFactor(at),
				depressions.raise(at.x(), at.z()), valleys.stretch(at.x(), at.z()), coastPosition, shallowSea, windswept);
	}

	private Position wrap(double x, double z) {
		double size = grid.worldSize();
		double wrappedX = x - size * Math.floor((x + halfSize) / size);
		double wrappedZ = z - size * Math.floor((z + halfSize) / size);
		return new Position(wrappedX, wrappedZ, wrappedX + halfSize, wrappedZ + halfSize, wrappedX == x && wrappedZ == z);
	}

	/** Fades out from the cell's irregular core and towards the next cell. */
	private double terrainStrength(CellGrid.Nearest nearest) {
		if (targets[nearest.first()] == null) {
			return 0.0;
		}
		double coreDistance = nearest.firstDistance() / coreShapes.radiusScale(nearest.first(), nearest.firstOffsetX(), nearest.firstOffsetZ());
		double borderDistance = nearest.secondDistance() - nearest.firstDistance();
		return coreStrength(coreDistance, grid.cellSize()) * smoothstep(borderDistance / (CORE_BORDER_SHARE * grid.cellSize()));
	}

	/** Found from a displaced position so that borders curve; the displacement fades out towards feature points, so cores keep their climate. */
	private int climateCell(Position at, CellGrid.Nearest nearest) {
		double fade = smoothstep(nearest.islandDistance() / (WARP_FADE_SHARE * grid.cellSize()));
		double warp = BORDER_WARP_SHARE * grid.cellSize() * fade;
		double fineWarp = FINE_BORDER_WARP_SHARE * grid.cellSize() * fade;
		double u = at.u() + warp * signed(warps.borderX(), at.u(), at.v()) + fineWarp * signed(warps.fineBorderX(), at.u(), at.v());
		double v = at.v() + warp * signed(warps.borderZ(), at.u(), at.v()) + fineWarp * signed(warps.fineBorderZ(), at.u(), at.v());
		return nearestIslandCell(u, v, borders.at(at.x(), at.z()));
	}

	private static double signed(TileableNoise noise, double u, double v) {
		return 2.0 * noise.sample(u, v) - 1.0;
	}

	/**
	 * By the distance with the penalties of {@link TerrainBorders}. Only island cells take part, so their areas reach out to the coast. Borders
	 * are hard: blended climate would form thin seams of a third biome.
	 */
	private int nearestIslandCell(double u, double v, TerrainBorders.Landscape landscape) {
		int nearest = -1;
		double nearestDistance = Double.MAX_VALUE;
		for (int cell : islandCandidates[grid.cellAt((int) Math.floor(u / grid.cellSize()), (int) Math.floor(v / grid.cellSize()))]) {
			// Across the seam, so positions on either side of it find the same cells.
			double offsetX = grid.wrapOffset(u - grid.featureU(cell));
			double offsetZ = grid.wrapOffset(v - grid.featureV(cell));
			if (offsetX * offsetX + offsetZ * offsetZ >= nearestDistance * nearestDistance) {
				continue;
			}
			double distance = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ) + grid.cellSize() * landscape.distance(landscapes[cell]);
			if (distance < nearestDistance) {
				nearest = cell;
				nearestDistance = distance;
			}
		}
		return nearest;
	}

	/** 1 at the seam, 0 well inside the margin. The start varies with noise, so its contours do not run parallel to the edge. */
	private double seamFactor(Position at) {
		double distanceToEdge = Math.min(halfSize - Math.abs(at.x()), halfSize - Math.abs(at.z()));
		if (distanceToEdge > (MAX_SEAM_FADE_START_SHARE + SEAM_FADE_WIDTH_SHARE) * marginBlocks + 1.0) {
			return 0.0;
		}
		// Transposed, so the variation differs from the border displacement.
		double start = Math.clamp(SEAM_FADE_START_SHARE + SEAM_FADE_VARIATION_SHARE * signed(warps.oceanX(), at.v(), at.u())
				+ FINE_SEAM_FADE_VARIATION_SHARE * signed(warps.fineBorderZ(), at.v(), at.u()), MIN_SEAM_FADE_START_SHARE, MAX_SEAM_FADE_START_SHARE);
		return 1.0 - smoothstep((distanceToEdge - start * marginBlocks) / (SEAM_FADE_WIDTH_SHARE * marginBlocks));
	}

	/** The value after the layout, from the vanilla one read at the {@link #window}. */
	public float climate(ClimateParameter parameter, float vanillaValue, CellLookup cell) {
		if (parameter.shapesTerrain()) {
			float value = normalization.apply(parameter, vanillaValue);
			if (parameter == ClimateParameter.CONTINENTALNESS) {
				value = depressions.lift(value, cell.continentalnessRaise(), cell.coastPosition());
			}
			if (cell.terrainStrength() != 0.0) {
				value += (float) (cell.terrainStrength() * targets[cell.terrainCell()].terrainShift()[parameter.ordinal()]);
			}
			return parameter == ClimateParameter.WEIRDNESS ? ValleyNarrowing.narrow(value, cell.valleyStretch()) : value;
		}
		double value = cell.climateCell() < 0 ? vanillaValue : targets[cell.climateCell()].box().climate().get(parameter).clamp(vanillaValue);
		if (parameter == ClimateParameter.TEMPERATURE && seaClimate != SeaClimate.AUTOMATIC) {
			// No fade towards the seam, as the patches continue across it; beyond the edge there is only sea.
			return (float) lerp(Math.max(cell.oceanShare(), cell.seamFactor()), value, seaTemperature(cell));
		}
		if (cell.oceanShare() > 0.0) {
			value = lerp(cell.oceanShare(), value, ocean.rangeAt(parameter, cell.oceanU(), cell.oceanV()).clamp(vanillaValue));
		}
		return (float) lerp(cell.seamFactor(), value, SEAM_CLIMATE);
	}

	public SeaClimate seaClimate() {
		return seaClimate;
	}

	/** Large patches, leaning towards the temperature of the coast. */
	private double seaTemperature(CellLookup cell) {
		double noise = SEA_PATCH_CONTRAST * signed(seaPatches, cell.oceanU(), cell.oceanV());
		double patch = lerp(Math.clamp(0.5 + 0.5 * noise, 0.0, 1.0), seaClimate.coldest(), seaClimate.warmest());
		float coast = ocean.rangeAt(ClimateParameter.TEMPERATURE, cell.oceanU(), cell.oceanV()).center();
		return lerp(SEA_COAST_SHARE, patch, seaClimate.clamp(coast));
	}

	/**
	 * For choosing biomes only: the full shift where the terrain is shifted at least halfway, none elsewhere, so no rings of other biomes
	 * form around a core.
	 */
	public float biomeShiftCorrection(ClimateParameter parameter, CellLookup cell) {
		double strength = cell.terrainStrength();
		if (strength == 0.0) {
			return 0.0F;
		}
		double stepped = strength >= BIOME_SHIFT_STEP ? 1.0 : 0.0;
		return (float) ((stepped - strength) * targets[cell.terrainCell()].terrainShift()[parameter.ordinal()]);
	}

	public boolean isWindsweptCell(CellLookup cell) {
		return hasIslandCell(cell) && isWindswept(cell.climateCell());
	}

	private boolean isWindswept(int cell) {
		return targets[cell] != null && targets[cell].target().windswept();
	}

	/** Not on the open sea and at the seam. */
	private static boolean hasIslandCell(CellLookup cell) {
		return cell.oceanShare() < 1.0 && cell.seamFactor() <= 0.0 && cell.climateCell() >= 0;
	}

	/** The open sea and the seam stay vanilla. */
	public int region(CellLookup cell) {
		return hasIslandCell(cell) ? targets[cell.climateCell()].box().region() : TargetBox.VANILLA_REGION;
	}

	/** The one whose oceans lie at a position of the sea: equal shares, in large patches with curved borders. */
	public int oceanRegion(List<Integer> regions, double x, double z) {
		double warp = OCEAN_WARP_SHARE * grid.cellSize();
		double u = x + halfSize;
		double v = z + halfSize;
		double warpedU = u + warp * signed(warps.oceanX(), u, v);
		double warpedV = v + warp * signed(warps.oceanZ(), u, v);
		int strongest = TargetBox.VANILLA_REGION;
		double most = -1.0;
		for (int region : regions) {
			TileableNoise noise = new TileableNoise(seed + (region + 1) * OCEAN_REGION_SALT, OCEAN_REGION_WAVELENGTH, grid.worldSize());
			double strength = noise.sample(warpedU, warpedV);
			if (strength > most) {
				most = strength;
				strongest = region;
			}
		}
		return strongest;
	}

	/** Empty on the open sea and at the seam. */
	public Optional<String> target(CellLookup cell) {
		return hasIslandCell(cell) ? Optional.of(targets[cell.climateCell()].target().biome()) : Optional.empty();
	}

	public CaveSpots caveSpots() {
		return caveSpots;
	}

	public List<HollowSpot> hollows() {
		return hollows;
	}

	/** Null outside the hollows, empty around one without a biome there; {@code height} is the ground above the sea in blocks. */
	public @Nullable String hollowBiomeAt(double x, double z, DoubleSupplier height) {
		for (HollowSpot hollow : hollows) {
			if (hollow.isNear(x, z)) {
				return hollow.biomeAt(x, z, height.getAsDouble(), signed(warps.fineBorderX(), x + halfSize, z + halfSize));
			}
		}
		return null;
	}

	public IslandShape shape() {
		return shape;
	}

	/** Where the island reads the vanilla climate. */
	public TerrainWindow window() {
		return window;
	}

	public SurfaceHeight surface() {
		return surface;
	}

	public int cellSizeBlocks() {
		return (int) Math.round(grid.cellSize());
	}

	public Statistics statistics() {
		return statistics;
	}

	public List<Placement> placements() {
		List<Placement> placements = new ArrayList<>();
		for (int cell = 0; cell < targets.length; cell++) {
			BiomePlacer.CellTarget placed = targets[cell];
			if (placed != null) {
				double shift = 0.0;
				for (float value : placed.terrainShift()) {
					shift += Math.abs(value);
				}
				placements.add(new Placement(placed.target().biome(), placed.box().region(), grid.featureU(cell) - halfSize,
						grid.featureV(cell) - halfSize, shift));
			}
		}
		return placements;
	}

	public Map<String, Integer> cellCounts() {
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (BiomePlacer.CellTarget placed : targets) {
			if (placed != null) {
				counts.merge(placed.target().biome(), 1, Integer::sum);
			}
		}
		return counts;
	}
}

package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.worldgen.Interpolation;
import de.madbyte.finisterra.worldgen.TileableNoise;

/**
 * The island of a world, seeded with its coast: turns continentalness into a superellipse outline with a varied coast,
 * a coastal profile around the shoreline and open ocean in the margin. Details: docs/agents/island-shape.md.
 */
public final class IslandShape {
	/** Deep ocean in vanilla terms; below about -1.02 vanilla builds mushroom islands. */
	public static final float OPEN_OCEAN_CONTINENTALNESS = -0.9F;
	/** Where vanilla's terrain climbs from the shelf to sea level; the shoreline lies there. */
	public static final float SHORE_CONTINENTALNESS = -0.16F;
	/** Just below vanilla's coast range (from -0.19), where ocean biomes begin. */
	private static final float SEA_BIOME_CONTINENTALNESS = -0.21F;
	/** Ocean biomes from this far off the shoreline on. */
	private static final double SEA_BIOME_BLOCKS = 12.0;
	/** Vanilla erosion from which on terrain is lowland without mountains, see {@link #erosion}. */
	private static final float COASTAL_EROSION = 0.1F;
	/** Share of the way to {@link #COASTAL_EROSION} that the coastal lowland goes at the shoreline. */
	private static final double MAX_COASTAL_LOWERING = 0.8;
	/** {@link #riseWeight} inland of the land rise; within the climate range, so density ranges stay true. */
	public static final double BEYOND_RISE = 1.1;
	/** {@link #riseWeight} seawards of the coast band, where cliffs change nothing. */
	public static final double BEYOND_BAND = -1.1;
	/** The top of vanilla's coast band, where its beaches end and the land starts to rise. */
	public static final float BEACH_CONTINENTALNESS = -0.11F;
	/** Width of the coast band; {@link #coastPosition} counts in this unit. */
	private static final double COAST_BLOCKS = 64.0;
	/** Where the shoreline lies across the coast band. */
	private static final double SHORE_POSITION = 0.5;
	/** How far seawards the cliff face counts the distance; buttresses end well before, and the open ocean lies infinitely far. */
	private static final double CLIFF_SEA_BLOCKS = 32.0;
	/** {@link #cliffOffset} on mushroom islets, which keep their height: surface y 320. */
	public static final double NO_CAP = 1.5;
	/** {@link #cliffOffset} in front of a cliff's wall: it caps the terrain there, but never raises it. */
	public static final double CLIFF_SEA_FLOOR = offsetOf(CliffFace.SEA_FLOOR_Y);
	/** Land counts as inland from this far behind the shoreline on, fully from {@link #FULL_INLAND_BLOCKS}. */
	private static final double INLAND_BLOCKS = 32.0;
	private static final double FULL_INLAND_BLOCKS = 96.0;
	/** From the shoreline down to the open ocean, see {@link #seaFloorContinentalness}. */
	private static final double SEA_FLOOR_BLOCKS = 200.0;
	/** Width of the sea floor beyond the coast band, in coast positions. */
	private static final double SHELF_SHARE = SEA_FLOOR_BLOCKS / COAST_BLOCKS - SHORE_POSITION;
	/** Share of the margin the sea floor may reach into at most; the rest stays uniform open ocean up to the seam. */
	private static final double MARGIN_SHELF_SHARE = 0.85;
	/** Noise above this forms bays, noise below it headlands. */
	private static final double BAY_THRESHOLD = 0.55;
	/** Share by which headlands narrow the coast band at most; the shoreline in its middle moves seawards by half of it. */
	private static final double HEADLAND_NARROWING = 0.5;
	/** Headlands fill dents up to {@code MAX_REFILL} of their depth, fully from this headland strength on. */
	private static final double FULL_REFILL_HEADLAND = 0.7;
	private static final double MAX_REFILL = 0.9;

	private final IslandGeometry geometry;
	private final CoastNoise coast;
	private final Lobes indentations;
	private final Lobes outline;
	private final MushroomIslets islets;
	private final TileableNoise cliffs;
	private final TileableNoise cliffDetail;
	private final TileableNoise buttresses;
	private final TileableNoise coarseCliff;
	private final double riseShare;
	private final double marginShelfBlocks;
	/** From this distance behind the deformed outline on, the coast changes nothing, whatever the noise and the indentations do. */
	private final double clearOfCoastBlocks;

	IslandShape(IslandGeometry geometry, CoastNoise coast, Lobes indentations, Lobes outline, MushroomIslets islets, TileableNoise cliffs,
			TileableNoise cliffDetail, TileableNoise buttresses, TileableNoise coarseCliff) {
		this.geometry = geometry;
		this.coast = coast;
		this.indentations = indentations;
		this.outline = outline;
		this.islets = islets;
		this.cliffs = cliffs;
		this.cliffDetail = cliffDetail;
		this.buttresses = buttresses;
		this.coarseCliff = coarseCliff;
		this.riseShare = geometry.landRiseBlocks() / COAST_BLOCKS;
		this.marginShelfBlocks = Math.min(SHELF_SHARE * COAST_BLOCKS, MARGIN_SHELF_SHARE * geometry.marginBlocks());
		double scale = geometry.indentationScale();
		double indentationInset = geometry.halfSize() * scale / (1.0 - scale);
		this.clearOfCoastBlocks = geometry.bayDepthBlocks() + COAST_BLOCKS * SHORE_POSITION + geometry.landRiseBlocks() + indentationInset;
	}

	public IslandGeometry geometry() {
		return geometry;
	}

	/**
	 * Position across the coast band of a column: 0 at its seaward edge, the shoreline at {@link #SHORE_POSITION}, the rise
	 * behind it ends {@link IslandGeometry#landRiseBlocks} later. Negative beyond the band, negative infinity where the
	 * open ocean begins, positive infinity where the coast changes nothing. Not a block unit.
	 */
	public double coastPosition(int blockX, int blockZ) {
		return coastPosition(blockX + 0.5, blockZ + 0.5);
	}

	public double coastPosition(double x, double z) {
		double halfSize = geometry.halfSize();
		int margin = geometry.marginBlocks();
		double regularRadius = geometry.regularRadius(x, z);
		double regularDistance = halfSize * (1.0 - regularRadius) - margin;
		if (regularDistance <= -marginShelfBlocks) {
			return Double.NEGATIVE_INFINITY;
		}
		double angle = Math.atan2(z, x);
		double deformedRadius = regularRadius / (1.0 - geometry.outlineScale() * outline.depth(angle));
		double baseDistance = halfSize * (1.0 - deformedRadius) - margin;
		if (baseDistance >= clearOfCoastBlocks) {
			return Double.POSITIVE_INFINITY;
		}
		double radius = deformedRadius / (1.0 - geometry.indentationScale() * indentations.depth(angle));
		double distanceIntoLand = halfSize * (1.0 - radius) - margin;
		double position = bandPosition(x, z, distanceIntoLand, baseDistance, regularDistance);
		// In narrow margins the sea floor ends sooner, so the outer margin stays uniform open ocean.
		return regularDistance < 0.0 ? Math.min(position, regularDistance / marginShelfBlocks * SHELF_SHARE) : position;
	}

	/**
	 * @param distanceIntoLand distance behind the outline with its deformation and indentations
	 * @param baseDistance     the same without indentations: headlands fill those back up, not the deformation
	 * @param regularDistance  the same without deformation, the outermost outline that headlands level off towards
	 */
	private double bandPosition(double x, double z, double distanceIntoLand, double baseDistance, double regularDistance) {
		double noise = coast.sample(x, z);
		if (noise >= BAY_THRESHOLD) {
			double bayDepth = geometry.bayDepthBlocks() * (noise - BAY_THRESHOLD) / (1.0 - BAY_THRESHOLD);
			return (distanceIntoLand - bayDepth) / COAST_BLOCKS;
		}
		double headland = (BAY_THRESHOLD - noise) / BAY_THRESHOLD;
		double refill = MAX_REFILL * Math.min(1.0, headland / FULL_REFILL_HEADLAND)
				* Math.max(0.0, baseDistance - distanceIntoLand);
		double band = bandBlocks(noise);
		double headroom = Math.max(0.0, regularDistance - distanceIntoLand - refill);
		double reach = headroomReach(geometry.headlandReachShare() * geometry.bayDepthBlocks() * headland, headroom);
		return (distanceIntoLand + refill + reach) / band;
	}

	/** Width of the coast band in blocks: headlands narrow it. */
	private static double bandBlocks(double coastNoise) {
		double headland = Math.max(0.0, (BAY_THRESHOLD - coastNoise) / BAY_THRESHOLD);
		return COAST_BLOCKS * (1.0 - HEADLAND_NARROWING * headland);
	}

	/**
	 * Along cliff stretches the terrain's bound around the shoreline, as an offset ({@code (y − 128) / 128}), see
	 * {@link CliffFace}: above {@link #CLIFF_SEA_FLOOR} it also raises the terrain towards the land's own height.
	 */
	public double cliffOffset(int blockX, int blockZ) {
		double x = blockX + 0.5;
		double z = blockZ + 0.5;
		// The cliff noise reaches out to sea; mushroom islets there keep their height.
		if (isletDepth(blockX, blockZ) > 0.0) {
			return NO_CAP;
		}
		double blocks = Math.max(-CLIFF_SEA_BLOCKS, (coastPosition(x, z) - SHORE_POSITION) * bandBlocks(coast.sample(x, z)));
		double y = CliffFace.surfaceY(Math.min(blocks, geometry.landRiseBlocks()), cliffDetail(x, z), coarseCliff.sample(x, z),
				buttresses.sample(x, z), geometry.coastalCliffs(), geometry.landRiseBlocks());
		return offsetOf(y);
	}

	private static double offsetOf(double surfaceY) {
		return (surfaceY - 128.0) / 128.0;
	}

	/** The reach, levelling off smoothly below the headroom instead of being cut there. */
	private static double headroomReach(double reach, double headroom) {
		return headroom <= 0.0 ? 0.0 : headroom * (1.0 - Math.exp(-reach / headroom));
	}

	/**
	 * The coastal profile: behind the shoreline a rise to the terrain's value over the land rise, seawards a straight
	 * ramp down to the open ocean, never below it.
	 */
	public float continentalness(float continentalness, double coastPosition) {
		if (coastPosition >= SHORE_POSITION + riseShare) {
			return continentalness;
		}
		// Values below the shoreline (ponds in the coast band) stay low, so the profile has no step there; seawards the
		// floor never rises above them, so a depression behind the shore opens into the sea instead of keeping a strip of land.
		float shore = Math.min(continentalness, SHORE_CONTINENTALNESS);
		double profile = coastPosition >= SHORE_POSITION
				? Interpolation.lerp(landRiseShare(coastPosition), shore, continentalness)
				: Math.min(shore, seaFloorContinentalness((SHORE_POSITION - coastPosition) * COAST_BLOCKS));
		return (float) Math.max(OPEN_OCEAN_CONTINENTALNESS, profile);
	}

	/**
	 * Where a column lies in the land rise: 0 at the shoreline rising smoothly to 1 at its end, as the profile; -1 seawards
	 * in the coast band, {@link #BEYOND_BAND} beyond it and {@link #BEYOND_RISE} inland of the rise, all outside 0 to 1.
	 */
	public double riseWeight(double coastPosition) {
		if (coastPosition < SHORE_POSITION) {
			return coastPosition >= 0.0 ? -1.0 : BEYOND_BAND;
		}
		return isClearOfCoast(coastPosition) ? BEYOND_RISE : landRiseShare(coastPosition);
	}

	/** How far into a mushroom islet a column lies: 0 outside, 1 at its center. */
	public double isletDepth(int blockX, int blockZ) {
		return islets.depth(blockX + 0.5, blockZ + 0.5);
	}

	/** The coastal profile with the mushroom islets, for a column whose {@link #isletDepth} is known. */
	public float continentalness(float continentalness, double coastPosition, double isletDepth) {
		return MushroomIslets.continentalness(continentalness(continentalness, coastPosition), isletDepth);
	}

	static double seaFloorContinentalness(double blocksOut) {
		return Interpolation.lerp(Math.min(1.0, blocksOut / SEA_FLOOR_BLOCKS), SHORE_CONTINENTALNESS, OPEN_OCEAN_CONTINENTALNESS);
	}

	/** 0 at and before the shoreline, rising smoothly to 1 at the end of the land rise. */
	private double landRiseShare(double coastPosition) {
		return Interpolation.smoothstep((coastPosition - SHORE_POSITION) / riseShare);
	}

	/**
	 * The coastal lowland: low erosion is raised partly towards flat terrain, most at the shoreline and fading out over
	 * the land rise. Continentalness alone does not flatten mountains with low erosion; vanilla builds cliffs at its
	 * coasts there.
	 */
	public float erosion(float erosion, double coastPosition) {
		double lowering = MAX_COASTAL_LOWERING * (1.0 - landRiseShare(coastPosition));
		return (float) (erosion + lowering * Math.max(0.0F, COASTAL_EROSION - erosion));
	}

	/** 0 … 1 along the coast, own seed: where it is high, the coast keeps vanilla's cliffs instead of being smoothed. */
	public double cliffNoise(double x, double z) {
		return cliffs.sample(x, z);
	}

	/** 0 … 1, fine: shifts a cliff's face back and forth along the coast. */
	public double cliffDetail(double x, double z) {
		return cliffDetail.sample(x, z);
	}

	/** 0 on land, 1 seawards of the coast band, smooth over the water in between; along this world's bays and headlands. */
	public double shoreSeaShare(double x, double z) {
		double position = coastPosition(x, z);
		return position >= SHORE_POSITION ? 0.0 : 1.0 - Interpolation.smoothstep(position / SHORE_POSITION);
	}

	/** 0 up to {@link #INLAND_BLOCKS} behind the shoreline, rising smoothly to 1 at {@link #FULL_INLAND_BLOCKS}. */
	public double inlandShare(double x, double z) {
		double blocksBehindShore = (coastPosition(x, z) - SHORE_POSITION) * COAST_BLOCKS;
		return Interpolation.smoothstep((blocksBehindShore - INLAND_BLOCKS) / (FULL_INLAND_BLOCKS - INLAND_BLOCKS));
	}

	/** Land beyond the coast band, where the coast leaves the land as it is apart from the rise. */
	public boolean isBeyondCoastBand(double x, double z) {
		return coastPosition(x, z) >= 1.0;
	}

	public boolean isClearOfCoast(double x, double z) {
		return isClearOfCoast(coastPosition(x, z));
	}

	/** Half the width of the land around the center that no bay or indentation reaches, along the axes. */
	public double sureLandHalfWidth() {
		return Math.max(16.0, geometry.halfSize() - geometry.marginBlocks() - clearOfCoastBlocks);
	}

	/** Whether the coast changes neither continentalness nor erosion at this {@link #coastPosition}. */
	public boolean isClearOfCoast(double coastPosition) {
		return coastPosition >= SHORE_POSITION + riseShare;
	}

	/**
	 * The continentalness that biomes are chosen with: ocean biomes from {@link #SEA_BIOME_BLOCKS} off the shoreline on.
	 * The terrain's continentalness there still lies in vanilla's coast range, which would give land biomes over water.
	 */
	public float biomeContinentalness(float continentalness, int blockX, int blockZ) {
		if (continentalness <= SEA_BIOME_CONTINENTALNESS || coastPosition(blockX, blockZ) > SHORE_POSITION - SEA_BIOME_BLOCKS / COAST_BLOCKS) {
			return continentalness;
		}
		return SEA_BIOME_CONTINENTALNESS;
	}
}

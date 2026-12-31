package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.worldgen.Interpolation;

/**
 * Turns continentalness into the island of a world: a superellipse outline with a varied coast, a coastal profile and open ocean in
 * the margin. Details: docs/agents/island-shape.md.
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
	/** The top of vanilla's coast band, where its beaches end and the land starts to rise. */
	public static final float BEACH_CONTINENTALNESS = -0.11F;
	/** The unit of {@link #coastPosition}. */
	private static final double COAST_BLOCKS = 64.0;
	/** In coast positions. */
	private static final double SHORE_POSITION = 0.5;
	/** Land counts as inland from this far behind the shoreline on, fully from {@link #FULL_INLAND_BLOCKS}. */
	private static final double INLAND_BLOCKS = 32.0;
	private static final double FULL_INLAND_BLOCKS = 96.0;
	/** From the shoreline down to the open ocean, see {@link #seaFloorContinentalness}. */
	private static final double SEA_FLOOR_BLOCKS = 200.0;
	/** Beyond the coast band, in coast positions. */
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
	private final double riseShare;
	private final double marginShelfBlocks;
	/** From this distance behind the deformed outline on, the coast changes nothing. */
	private final double clearOfCoastBlocks;

	IslandShape(IslandGeometry geometry, CoastNoise coast, Lobes indentations, Lobes outline, MushroomIslets islets) {
		this.geometry = geometry;
		this.coast = coast;
		this.indentations = indentations;
		this.outline = outline;
		this.islets = islets;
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
	 * 0 at the seaward edge of the coast band, the shoreline at {@link #SHORE_POSITION}, 1 at its landward edge; not in blocks. Negative
	 * infinity where the open ocean begins, positive infinity where the coast changes nothing.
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
		// In narrow margins the sea floor ends sooner, so the outer margin stays uniform open ocean. Headlands may reach
		// past the outline by the overreach, which fades out towards the end of the sea floor.
		double shifted = regularDistance + geometry.overreachBlocks() * Math.max(0.0, 1.0 + regularDistance / marginShelfBlocks);
		return shifted < 0.0 ? Math.min(position, shifted / marginShelfBlocks * SHELF_SHARE) : position;
	}

	/**
	 * {@code baseDistance} lacks the indentations, which headlands fill back up; {@code regularDistance} also the deformation, the
	 * outermost outline that headlands level off towards.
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
		double band = COAST_BLOCKS * (1.0 - HEADLAND_NARROWING * headland);
		double headroom = Math.max(0.0, regularDistance + geometry.overreachBlocks() - distanceIntoLand - refill);
		double reach = headroomReach(geometry.headlandReachShare() * geometry.bayDepthBlocks() * headland, headroom);
		return (distanceIntoLand + refill + reach) / band;
	}

	/** Levels off smoothly below the headroom instead of being cut there. */
	private static double headroomReach(double reach, double headroom) {
		return headroom <= 0.0 ? 0.0 : headroom * (1.0 - Math.exp(-reach / headroom));
	}

	/** Behind the shoreline a rise to the terrain's value, seawards a straight ramp down to the open ocean. */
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

	/** 0 at the shoreline, rising smoothly to 1 at the end of the land rise; -1 seawards and {@link #BEYOND_RISE} inland of it. */
	public double riseWeight(double coastPosition) {
		if (coastPosition < SHORE_POSITION) {
			return -1.0;
		}
		return isClearOfCoast(coastPosition) ? BEYOND_RISE : landRiseShare(coastPosition);
	}

	/** 0 outside the mushroom islets, 1 at the center of one. */
	public double isletDepth(int blockX, int blockZ) {
		return islets.depth(blockX + 0.5, blockZ + 0.5);
	}

	/** The coastal profile with the mushroom islets. */
	public float continentalness(float continentalness, double coastPosition, double isletDepth) {
		return MushroomIslets.continentalness(continentalness(continentalness, coastPosition), isletDepth);
	}

	static double seaFloorContinentalness(double blocksOut) {
		return Interpolation.lerp(Math.min(1.0, blocksOut / SEA_FLOOR_BLOCKS), SHORE_CONTINENTALNESS, OPEN_OCEAN_CONTINENTALNESS);
	}

	/** 0 up to the shoreline, 1 at the end of the land rise. */
	private double landRiseShare(double coastPosition) {
		return Interpolation.smoothstep((coastPosition - SHORE_POSITION) / riseShare);
	}

	/**
	 * Raises low erosion near the shoreline towards flat terrain: continentalness alone does not flatten mountains, and vanilla builds
	 * cliffs at its coasts there.
	 */
	public float erosion(float erosion, double coastPosition) {
		double lowering = MAX_COASTAL_LOWERING * (1.0 - landRiseShare(coastPosition));
		return (float) (erosion + lowering * Math.max(0.0F, COASTAL_EROSION - erosion));
	}

	/** 0 on land, 1 seawards of the coast band, smooth in between. */
	public double shoreSeaShare(double x, double z) {
		double position = coastPosition(x, z);
		return position >= SHORE_POSITION ? 0.0 : 1.0 - Interpolation.smoothstep(position / SHORE_POSITION);
	}

	/** 0 up to {@link #INLAND_BLOCKS} behind the shoreline, 1 from {@link #FULL_INLAND_BLOCKS} on. */
	public double inlandShare(double x, double z) {
		double blocksBehindShore = blocksBehindShore(coastPosition(x, z));
		return Interpolation.smoothstep((blocksBehindShore - INLAND_BLOCKS) / (FULL_INLAND_BLOCKS - INLAND_BLOCKS));
	}

	/** Roughly, within the coast band; negative seawards. */
	public double blocksBehindShore(double coastPosition) {
		return (coastPosition - SHORE_POSITION) * COAST_BLOCKS;
	}

	/** The coast changes nothing there apart from the rise. */
	public boolean isBeyondCoastBand(double x, double z) {
		return coastPosition(x, z) >= 1.0;
	}

	public boolean isClearOfCoast(double x, double z) {
		return isClearOfCoast(coastPosition(x, z));
	}

	/** Along the axes; no bay or indentation reaches it. */
	public double sureLandHalfWidth() {
		return Math.max(16.0, geometry.halfSize() - geometry.marginBlocks() - clearOfCoastBlocks);
	}

	public boolean isClearOfCoast(double coastPosition) {
		return coastPosition >= SHORE_POSITION + riseShare;
	}

	/**
	 * Ocean biomes from {@link #SEA_BIOME_BLOCKS} off the shoreline on: the terrain's continentalness there still lies in vanilla's coast
	 * range, which would give land biomes over water.
	 */
	public float biomeContinentalness(float continentalness, double coastPosition) {
		if (continentalness <= SEA_BIOME_CONTINENTALNESS || coastPosition > SHORE_POSITION - SEA_BIOME_BLOCKS / COAST_BLOCKS) {
			return continentalness;
		}
		return SEA_BIOME_CONTINENTALNESS;
	}
}

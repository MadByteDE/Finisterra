package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.config.CoastalCliffs;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.TileableNoise;

import java.util.Random;

/**
 * The parts of the island that follow from the settings alone; the coast also needs the world seed (see {@link #withCoastSeed}).
 * Details: docs/agents/island-shape.md.
 *
 * @param halfSize           half the width of the world in blocks
 * @param roundness          0 a square, 1 a circle
 * @param outlineScale       share of the radius by which the outline deformation pulls the outline in at most
 * @param bayDepthBlocks     how far bays reach inland at most
 * @param headlandReachShare how far the strongest headlands reach past the outline, as a share of the bay depth
 * @param indentationScale   share of the radius by which indentations dent the outline at most
 * @param mushroomIslets     how many mushroom islets lie in the margin, see {@link MushroomIslets}
 * @param coastalCliffs      how often stretches of coast keep vanilla's cliffs
 */
public record IslandGeometry(int halfSize, int marginBlocks, double roundness, double outlineScale, double bayDepthBlocks,
		double landRiseBlocks, double headlandReachShare, double indentationScale, double bayWavelength, int mushroomIslets,
		CoastalCliffs coastalCliffs) {
	/** Bays reach up to this share of the land half-width inland, deep enough for inlets and headlands between them. */
	private static final double BAY_DEPTH_SHARE = 0.15;
	private static final double MIN_BAY_DEPTH_BLOCKS = 24.0;
	private static final double MAX_BAY_DEPTH_BLOCKS = 246.0;
	private static final double BAY_WAVELENGTH_SHARE = 0.4;
	private static final double MIN_BAY_WAVELENGTH_BLOCKS = 96.0;
	private static final double MAX_BAY_WAVELENGTH_BLOCKS = 1384.0;
	/** Width of the rise from the shoreline to the terrain's continentalness, as a share of the land half-width. */
	private static final double LAND_RISE_SHARE = 0.15;
	private static final double MIN_LAND_RISE_BLOCKS = 32.0;
	private static final double MAX_LAND_RISE_BLOCKS = 96.0;
	/** Reach of the strongest headlands past the outline at {@code headland_reach} 100 %, as a share of the bay depth. */
	private static final double HEADLAND_REACH = 2.5;
	/** Share of the land half-width by which indentations dent the outline at most. */
	private static final double INDENTATION_DEPTH_SHARE = 0.2;
	/** Wavelength of the noise that lets cliff faces jut out and recede. */
	private static final double CLIFF_DETAIL_WAVELENGTH_BLOCKS = 24.0;
	/** Buttresses in front of cliff walls, a few per stretch. */
	private static final double BUTTRESS_WAVELENGTH_BLOCKS = 40.0;
	/** Coves and protruding sections of cliff walls, and the depth of the plateau behind them. */
	private static final double COARSE_CLIFF_WAVELENGTH_BLOCKS = 48.0;
	/** One mushroom islet per started island size of this many chunks. */
	private static final int CHUNKS_PER_MUSHROOM_ISLET = 128;
	private static final String MUSHROOM_FIELDS = "minecraft:mushroom_fields";

	public static IslandGeometry of(FiniteWorldSettings settings) {
		int halfSize = settings.worldBlocks() / 2;
		int marginBlocks = settings.oceanMarginChunks() * 16;
		// The world grows by the deformation; its mean outline lies at the island size.
		double outlineScale = 2.0 * settings.outlineDeformation() / (100.0 + settings.outlineDeformation());
		double landHalfWidth = (halfSize - marginBlocks) * (1.0 - outlineScale / 2.0);
		double bayDepth = Math.clamp(Math.round(BAY_DEPTH_SHARE * landHalfWidth), MIN_BAY_DEPTH_BLOCKS, MAX_BAY_DEPTH_BLOCKS);
		double landRise = Math.clamp(LAND_RISE_SHARE * landHalfWidth, MIN_LAND_RISE_BLOCKS, MAX_LAND_RISE_BLOCKS);
		double headlandReach = settings.headlandReach() / 100.0 * HEADLAND_REACH;
		double indentationScale = INDENTATION_DEPTH_SHARE * landHalfWidth / halfSize;
		double wavelength = Math.clamp(BAY_WAVELENGTH_SHARE * landHalfWidth, MIN_BAY_WAVELENGTH_BLOCKS, MAX_BAY_WAVELENGTH_BLOCKS);
		int islets = settings.ruleFor(MUSHROOM_FIELDS).enabled() ? Math.ceilDiv(settings.islandChunks(), CHUNKS_PER_MUSHROOM_ISLET) : 0;
		return new IslandGeometry(halfSize, marginBlocks, settings.islandRoundness() / 100.0, outlineScale, bayDepth, landRise,
				headlandReach, indentationScale, wavelength, islets, settings.coastalCliffs());
	}

	/** The island with the coast of a world, whose seed is only known once its terrain is compiled. */
	public IslandShape withCoastSeed(long seed) {
		Random random = new Random(seed);
		CoastNoise coast = CoastNoise.create(seed, random, bayWavelength, 2.0 * halfSize);
		Lobes indentations = Lobes.indentations(random.nextLong());
		Lobes outline = Lobes.outline(random.nextLong());
		MushroomIslets islets = MushroomIslets.place(this, mushroomIslets, new Random(random.nextLong()));
		// Cliff stretches: half the bay wavelength, so a long coast side is rarely all cliff or all smoothed.
		TileableNoise cliffs = new TileableNoise(random.nextLong(), bayWavelength / 2.0, 2.0 * halfSize);
		TileableNoise cliffDetail = new TileableNoise(random.nextLong(), CLIFF_DETAIL_WAVELENGTH_BLOCKS, 2.0 * halfSize);
		TileableNoise buttresses = new TileableNoise(random.nextLong(), BUTTRESS_WAVELENGTH_BLOCKS, 2.0 * halfSize);
		TileableNoise coarseCliff = new TileableNoise(random.nextLong(), COARSE_CLIFF_WAVELENGTH_BLOCKS, 2.0 * halfSize);
		return new IslandShape(this, coast, indentations, outline, islets, cliffs, cliffDetail, buttresses, coarseCliff);
	}

	/**
	 * 0 at the center, 1 on the undeformed outline. Level sets are superellipses |u|^p + |v|^p = r^p with p = 2 / roundness;
	 * p grows without bound towards the square.
	 */
	double regularRadius(double x, double z) {
		double u = Math.abs(x) / halfSize;
		double v = Math.abs(z) / halfSize;
		double larger = Math.max(u, v);
		if (roundness <= 0.0 || larger == 0.0) {
			return larger;
		}
		// Factored out of the p-norm, so that large exponents cannot overflow.
		double exponent = 2.0 / roundness;
		return larger * Math.pow(1.0 + Math.pow(Math.min(u, v) / larger, exponent), 1.0 / exponent);
	}
}

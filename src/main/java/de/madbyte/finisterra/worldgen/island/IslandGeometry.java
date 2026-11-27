package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.Random;

/**
 * The parts of the island that follow from the settings alone; the coast also needs the world seed (see {@link #withCoastSeed}).
 * Details: docs/agents/island-shape.md.
 *
 * @param halfSize           half the width of the world in blocks
 * @param roundness          0 a square, 1 a circle
 * @param outlineScale       share of the radius by which the outline deformation pulls the outline in at most
 * @param naturalness        0 for regular coasts of small islands, 1 for natural coasts of large ones
 * @param bayDepthBlocks     how far bays reach inland at most
 * @param headlandReachShare how far the strongest headlands reach past the outline, as a share of the bay depth
 * @param indentationScale   share of the radius by which indentations dent the outline at most
 * @param mushroomIslets     how many mushroom islets lie in the margin, see {@link MushroomIslets}
 */
public record IslandGeometry(int halfSize, int marginBlocks, double roundness, double outlineScale, double naturalness, double bayDepthBlocks,
		double landRiseBlocks, double headlandReachShare, double indentationScale, double bayWavelength, int mushroomIslets) {
	/** Mean land half-widths between which coasts turn from regular to natural (islands of 40 and 168 chunks). */
	private static final double REGULAR_LAND_HALF_WIDTH = 320.0;
	private static final double NATURAL_LAND_HALF_WIDTH = 1344.0;
	/** Bays reach this share of the land half-width inland, so small islands get small bays and lose little land. */
	private static final double BAY_DEPTH_SHARE = 0.15;
	private static final double MIN_BAY_DEPTH_BLOCKS = 24.0;
	private static final double MAX_BAY_DEPTH_BLOCKS = 96.0;
	private static final double NATURAL_EXTRA_BAY_DEPTH_BLOCKS = 300.0;
	private static final double BAY_WAVELENGTH_SHARE = 0.4;
	private static final double MIN_BAY_WAVELENGTH_BLOCKS = 96.0;
	private static final double MAX_BAY_WAVELENGTH_BLOCKS = 384.0;
	private static final double NATURAL_EXTRA_WAVELENGTH_BLOCKS = 1000.0;
	/** Width of the rise from the shoreline to the terrain's continentalness, as a share of the land half-width. */
	private static final double LAND_RISE_SHARE = 0.15;
	private static final double MIN_LAND_RISE_BLOCKS = 32.0;
	private static final double MAX_LAND_RISE_BLOCKS = 96.0;
	private static final double MIN_HEADLAND_REACH = 1.0;
	private static final double MAX_HEADLAND_REACH = 2.5;
	/** Share of the land half-width by which indentations dent the outline at most on fully natural islands. */
	private static final double INDENTATION_DEPTH_SHARE = 0.2;
	/** One mushroom islet per started island size of this many chunks. */
	private static final int CHUNKS_PER_MUSHROOM_ISLET = 128;
	private static final String MUSHROOM_FIELDS = "minecraft:mushroom_fields";

	public static IslandGeometry of(FiniteWorldSettings settings) {
		int halfSize = settings.worldBlocks() / 2;
		int marginBlocks = settings.oceanMarginChunks() * 16;
		// The world grows by the deformation; its mean outline lies at the island size.
		double outlineScale = 2.0 * settings.outlineDeformation() / (100.0 + settings.outlineDeformation());
		double landHalfWidth = (halfSize - marginBlocks) * (1.0 - outlineScale / 2.0);
		double naturalness = Interpolation.smoothstep((landHalfWidth - REGULAR_LAND_HALF_WIDTH) / (NATURAL_LAND_HALF_WIDTH - REGULAR_LAND_HALF_WIDTH));
		double bayDepth = Math.clamp(Math.round(BAY_DEPTH_SHARE * landHalfWidth), MIN_BAY_DEPTH_BLOCKS,
				MAX_BAY_DEPTH_BLOCKS + Math.round(naturalness * NATURAL_EXTRA_BAY_DEPTH_BLOCKS));
		double landRise = Math.clamp(LAND_RISE_SHARE * landHalfWidth, MIN_LAND_RISE_BLOCKS, MAX_LAND_RISE_BLOCKS);
		double headlandReach = settings.headlandReach() / 100.0 * Interpolation.lerp(naturalness, MIN_HEADLAND_REACH, MAX_HEADLAND_REACH);
		double indentationScale = naturalness * INDENTATION_DEPTH_SHARE * landHalfWidth / halfSize;
		double wavelength = Math.clamp(BAY_WAVELENGTH_SHARE * landHalfWidth, MIN_BAY_WAVELENGTH_BLOCKS,
				MAX_BAY_WAVELENGTH_BLOCKS + naturalness * NATURAL_EXTRA_WAVELENGTH_BLOCKS);
		int islets = settings.ruleFor(MUSHROOM_FIELDS).enabled() ? Math.ceilDiv(settings.islandChunks(), CHUNKS_PER_MUSHROOM_ISLET) : 0;
		return new IslandGeometry(halfSize, marginBlocks, settings.islandRoundness() / 100.0, outlineScale, naturalness, bayDepth, landRise,
				headlandReach, indentationScale, wavelength, islets);
	}

	/** The island with the coast of a world, whose seed is only known once its terrain is compiled. */
	public IslandShape withCoastSeed(long seed) {
		Random random = new Random(seed);
		CoastNoise coast = CoastNoise.create(seed, random, bayWavelength, 2.0 * halfSize);
		Lobes indentations = Lobes.indentations(random.nextLong());
		Lobes outline = Lobes.outline(random.nextLong());
		MushroomIslets islets = MushroomIslets.place(this, mushroomIslets, new Random(random.nextLong()));
		return new IslandShape(this, coast, indentations, outline, islets);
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

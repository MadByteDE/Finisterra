package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Guaranteed cave biomes that vanilla would not form enough of under the island: where one covers too little of the land, spots
 * get its climate below the surface, for choosing biomes only. Details: docs/agents/biome-layout.md.
 */
public final class CaveSpots {
	public static final CaveSpots NONE = new CaveSpots(List.of(), Map.of());
	/** From this {@code worldgen_version} on, a spot's temperature counts towards its cost. */
	public static final int TEMPERATURE_COST_SINCE_WORLDGEN_VERSION = 1;
	/** From this {@code worldgen_version} on, cave biomes that mods place by functions of their own get spots ({@link CaveTarget#patch}). */
	public static final int PATCHES_SINCE_WORLDGEN_VERSION = 5;
	/** Vanilla's cave biomes begin at this depth; the surface lies around 0. */
	public static final float CAVE_DEPTH = 0.2F;
	/** Vanilla's depth of the bottom biomes (deep dark). */
	public static final float BOTTOM_DEPTH = 1.1F;
	/** Spots of bottom biomes reach up to this height: higher, they formed wherever the natural depth nearly reached vanilla's. */
	private static final int BOTTOM_TOP_Y = -16;
	/** Radius of a spot in blocks, so that it has room for the biome's features and mobs. */
	private static final double SPOT_RADIUS = 64.0;
	/** Share of the land a guaranteed cave biome of default weight covers at least; below it, spots make up the difference (one at least). */
	private static final double MIN_LAND_SHARE = 0.015;
	/**
	 * The same for biomes that their mod sets in rare patches ({@link CaveTarget#patch}): one spot up to about island size 128. Above
	 * {@link #PATCH_GROWTH_LAND} (about island size 96) they grow with the island, up to {@link #SPOT_RADIUS}.
	 */
	private static final double PATCH_RADIUS = 45.0;
	private static final double PATCH_LAND_SHARE = 0.002;
	/** Patches shrink below this weight, the default of rare caves (DefaultBiomeRules). */
	private static final int FULL_PATCH_WEIGHT = 3;
	/** In blocks². */
	private static final double PATCH_GROWTH_LAND = 1.5E6;
	/** Up to the default weight; above it, the limit grows with the weight. */
	private static final int MAX_SPOTS_PER_BIOME = 4;
	/** Depth at which the natural cover is estimated, amid vanilla's cave biomes. */
	private static final float ESTIMATE_DEPTH = 0.5F;
	/** Vanilla reaches the bottom biomes only below high ground, which continentalness from here on stands for in the estimate. */
	private static final float HIGHLAND_CONTINENTALNESS = 0.3F;
	/** Candidate centers lie this far inland at least (see {@link IslandShape#inlandShare}), so little of a spot is flooded. */
	private static final double MIN_INLAND_SHARE = 0.5;
	/** The outline varies by up to this share of the radius, so spots are no circles. */
	private static final double IRREGULARITY = 0.3;
	private static final int[] HARMONICS = {2, 3, 4};
	private static final long SEED_SALT = 0x2545F4914F6CDD1DL;

	/** A spot with the climate box it takes the cave into and the shift of the terrain-shaping parameters (by ordinal) at its center. */
	public record Spot(CaveTarget target, TargetBox box, double x, double z, double radius, float[] shift, double[] phases) {
		boolean contains(double px, double pz) {
			double dx = px - x;
			double dz = pz - z;
			double reach = radius * (1.0 + IRREGULARITY);
			if (Math.abs(dx) > reach || Math.abs(dz) > reach) {
				return false;
			}
			double angle = Math.atan2(dz, dx);
			double sum = 0.0;
			double total = 0.0;
			for (int i = 0; i < HARMONICS.length; i++) {
				sum += Math.cos(HARMONICS[i] * angle + phases[i]) / HARMONICS[i];
				total += 1.0 / HARMONICS[i];
			}
			return Math.hypot(dx, dz) <= radius * (1.0 + IRREGULARITY * sum / total);
		}

		/** Whether the spot decides the biome at a block: deep enough, and for bottom spots not above {@link #BOTTOM_TOP_Y}. */
		public boolean appliesAt(float depth, int blockY) {
			boolean bottom = target.bottom();
			if (bottom && blockY > BOTTOM_TOP_Y) {
				return false;
			}
			return (bottom ? Math.max(depth, BOTTOM_DEPTH) : depth) >= CAVE_DEPTH;
		}

		/**
		 * The climate for choosing biomes at a block where the spot {@link #appliesAt}, by {@link ClimateParameter} ordinal,
		 * changed in place: terrain-shaping parameters shifted, temperature and humidity clamped into the spot's box. Returns
		 * the depth to choose with: bottom spots lift it to {@link #BOTTOM_DEPTH}, so their biome also forms under low land.
		 */
		public float apply(float[] climate, float depth) {
			for (ClimateParameter parameter : ClimateParameter.values()) {
				int index = parameter.ordinal();
				climate[index] = parameter.shapesTerrain() ? climate[index] + shift[index] : box.climate().get(parameter).clamp(climate[index]);
			}
			return target.bottom() ? Math.max(depth, BOTTOM_DEPTH) : depth;
		}

		/** Whether a block lies in the bottom biome of the spot, where aquifers stay dry as in vanilla's deep dark. */
		public boolean isDryBottom(int blockY) {
			return target.bottom() && blockY <= BOTTOM_TOP_Y;
		}
	}

	/** The radius of a cave biome's spots and the share of the land it covers at least with the default weight. */
	private record Extent(double radius, double landShare) {
		static Extent of(CaveTarget cave, double landBlocks) {
			if (!cave.patch()) {
				return new Extent(SPOT_RADIUS, MIN_LAND_SHARE);
			}
			double growth = Math.clamp(Math.pow(landBlocks / PATCH_GROWTH_LAND, 0.25), 1.0, SPOT_RADIUS / PATCH_RADIUS);
			// Patches of a very low weight are smaller, as most islands have only one that could be left out.
			double radius = PATCH_RADIUS * growth * Math.sqrt(Math.min(1.0, (double) cave.weight() / FULL_PATCH_WEIGHT));
			// The share grows with the area, so larger patches do not become fewer.
			return new Extent(radius, PATCH_LAND_SHARE * growth * growth);
		}
	}

	private record Sample(double x, double z, int region, float[] climate, boolean inland) {
	}

	private final List<Spot> spots;
	private final Map<String, Double> naturalShares;

	private CaveSpots(List<Spot> spots, Map<String, Double> naturalShares) {
		this.spots = List.copyOf(spots);
		this.naturalShares = Map.copyOf(naturalShares);
	}

	/**
	 * @param caves      cave targets; those of the random tier never get spots, except bottom ones with {@code bottomSpot}
	 * @param terrain    the vanilla climate read at the layout's terrain window, as {@link BiomeLayout#climate} takes it
	 * @param config     whether bottom biomes always get a spot, reaching up to {@link #BOTTOM_TOP_Y}, and the worldgen version
	 */
	static CaveSpots place(List<CaveTarget> caves, BiomeLayout layout, TerrainSampler terrain, BiomeLookup lookup, BiomeLayout.Config config,
			long seed) {
		boolean bottomSpot = config.bottomCaveSpot();
		boolean temperatureCost = config.worldgenVersion() >= TEMPERATURE_COST_SINCE_WORLDGEN_VERSION;
		List<CaveTarget> guaranteed = caves.stream().filter(cave -> cave.tier() != BiomeTier.RANDOM || bottomSpot && cave.bottom()).toList();
		if (guaranteed.isEmpty()) {
			return NONE;
		}
		double spacing = Math.max(16.0, 2.0 * layout.shape().geometry().halfSize() / 256.0);
		List<Sample> samples = landSamples(layout, terrain, spacing);
		if (samples.isEmpty()) {
			return NONE;
		}
		Map<String, Integer> natural = naturalCover(samples, guaranteed, lookup);
		return assignSpots(guaranteed, samples, natural, spacing, lookup, bottomSpot, temperatureCost, seed);
	}

	/** Samples on a grid over the land, without the shore. */
	private static List<Sample> landSamples(BiomeLayout layout, TerrainSampler terrain, double spacing) {
		IslandShape shape = layout.shape();
		double halfSize = shape.geometry().halfSize();
		List<Sample> samples = new ArrayList<>();
		for (double x = -halfSize + spacing / 2.0; x < halfSize; x += spacing) {
			for (double z = -halfSize + spacing / 2.0; z < halfSize; z += spacing) {
				if (shape.shoreSeaShare(x, z) > 0.0) {
					continue;
				}
				BiomeLayout.CellLookup cell = layout.locate(x, z);
				samples.add(new Sample(x, z, layout.region(cell), climateAt(layout, cell, terrain, x, z), shape.inlandShare(x, z) >= MIN_INLAND_SHARE));
			}
		}
		return samples;
	}

	/** Samples per biome as vanilla forms it amid the caves, plus the guaranteed bottom biomes below high ground. */
	private static Map<String, Integer> naturalCover(List<Sample> samples, List<CaveTarget> guaranteed, BiomeLookup lookup) {
		Map<String, Integer> natural = new HashMap<>();
		for (Sample sample : samples) {
			natural.merge(lookup.biomeAt(sample.region(), sample.climate(), ESTIMATE_DEPTH), 1, Integer::sum);
			if (sample.climate()[ClimateParameter.CONTINENTALNESS.ordinal()] >= HIGHLAND_CONTINENTALNESS) {
				String bottom = lookup.biomeAt(sample.region(), sample.climate(), BOTTOM_DEPTH);
				if (guaranteed.stream().anyMatch(cave -> cave.bottom() && cave.biome().equals(bottom))) {
					natural.merge(bottom, 1, Integer::sum);
				}
			}
		}
		return natural;
	}

	/**
	 * Spots for each guaranteed cave biome that covers too little of the land; bottom biomes get one with {@code bottomSpot}. What
	 * weights above the default add comes last, so it takes no room from the other caves and leaves the usual spots in place.
	 */
	private static CaveSpots assignSpots(List<CaveTarget> guaranteed, List<Sample> samples, Map<String, Integer> natural, double spacing,
			BiomeLookup lookup, boolean bottomSpot, boolean temperatureCost, long seed) {
		Random random = new Random(seed ^ SEED_SALT);
		double landBlocks = samples.size() * spacing * spacing;
		List<Spot> spots = new ArrayList<>();
		Map<String, Double> naturalShares = new LinkedHashMap<>();
		for (CaveTarget cave : guaranteed) {
			int found = natural.getOrDefault(cave.biome(), 0);
			naturalShares.put(cave.biome(), (double) found / samples.size());
			Extent extent = Extent.of(cave, landBlocks);
			int missing = missingSpots(extent, Math.min(1.0, cave.abundance()), found, samples.size(), spacing);
			if (bottomSpot && cave.bottom()) {
				missing = cave.tier() == BiomeTier.RANDOM ? 1 : Math.max(missing, 1);
			}
			addSpots(cave, extent.radius(), missing, samples, spots, lookup, temperatureCost, random);
		}
		for (CaveTarget cave : guaranteed) {
			if (cave.abundance() > 1.0 && cave.tier() != BiomeTier.RANDOM) {
				int placed = (int) spots.stream().filter(spot -> spot.target() == cave).count();
				Extent extent = Extent.of(cave, landBlocks);
				int missing = missingSpots(extent, cave.abundance(), natural.getOrDefault(cave.biome(), 0), samples.size(), spacing);
				addSpots(cave, extent.radius(), missing - placed, samples, spots, lookup, temperatureCost, random);
			}
		}
		return new CaveSpots(spots, naturalShares);
	}

	/** Spots that bring a cave biome from the samples found to its share of the land, times the abundance; negative if it has enough. */
	private static int missingSpots(Extent extent, double abundance, int found, int landSamples, double spacing) {
		double spotSamples = Math.PI * extent.radius() * extent.radius() / (spacing * spacing);
		double usualSamples = Math.max(spotSamples, extent.landShare() * landSamples);
		double wantedSamples = Math.max(spotSamples, abundance * usualSamples);
		return (int) Math.min(MAX_SPOTS_PER_BIOME * Math.max(1.0, abundance), Math.ceil((wantedSamples - found) / spotSamples));
	}

	/** Adds up to {@code count} spots of a cave biome, as many as find a place. */
	private static void addSpots(CaveTarget cave, double radius, int count, List<Sample> samples, List<Spot> spots, BiomeLookup lookup,
			boolean temperatureCost, Random random) {
		List<Sample> candidates = new ArrayList<>(samples);
		if (cave.patch()) {
			// Their climate fits nearly everywhere: without this all of them would lie at the western shore, where the samples begin.
			Collections.shuffle(candidates, random);
		}
		for (int i = 0; i < count; i++) {
			double[] phases = random.doubles(HARMONICS.length, 0.0, 2.0 * Math.PI).toArray();
			Spot spot = bestSpot(cave, radius, candidates, spots, lookup, phases, temperatureCost);
			if (spot == null) {
				break;
			}
			spots.add(spot);
		}
	}

	/** The climate the biome source chooses biomes with at a position, before caves. */
	private static float[] climateAt(BiomeLayout layout, BiomeLayout.CellLookup cell, TerrainSampler terrain, double x, double z) {
		float[] climate = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			float value = layout.climate(parameter, terrain.sample(parameter, x, z), cell);
			climate[parameter.ordinal()] = value + layout.biomeShiftCorrection(parameter, cell);
		}
		IslandShape shape = layout.shape();
		double position = shape.coastPosition(x, z);
		int continentalness = ClimateParameter.CONTINENTALNESS.ordinal();
		int erosion = ClimateParameter.EROSION.ordinal();
		climate[continentalness] = shape.continentalness(climate[continentalness], position);
		climate[erosion] = shape.erosion(climate[erosion], position);
		return climate;
	}

	/**
	 * The inland sample whose climate needs the least shift into one of the cave's boxes and then gives the cave, at least
	 * two full radii from all spots so far; without inland samples any land sample. With {@code temperatureCost} temperature counts
	 * too. Cave boxes can overlap, so the lookup checks the result.
	 */
	private static Spot bestSpot(CaveTarget cave, double radius, List<Sample> samples, List<Spot> spots, BiomeLookup lookup,
			double[] phases, boolean temperatureCost) {
		boolean anyInland = samples.stream().anyMatch(Sample::inland);
		float depth = cave.bottom() ? BOTTOM_DEPTH : ESTIMATE_DEPTH;
		Spot best = null;
		double bestCost = Double.MAX_VALUE;
		for (Sample sample : samples) {
			if (anyInland && !sample.inland()
					|| spots.stream().anyMatch(spot -> Math.hypot(spot.x() - sample.x(), spot.z() - sample.z()) < 2.0 * SPOT_RADIUS)) {
				continue;
			}
			for (TargetBox box : cave.boxes()) {
				float[] shift = new float[ClimateParameter.COUNT];
				float[] shifted = sample.climate().clone();
				double cost = 0.0;
				for (ClimateParameter parameter : ClimateParameter.values()) {
					int index = parameter.ordinal();
					ClimateRange range = box.climate().get(parameter);
					if (parameter.shapesTerrain()) {
						shift[index] = range.shiftInto(shifted[index]);
						shifted[index] += shift[index];
						cost += Math.abs(shift[index]);
					} else {
						float clamped = range.clamp(shifted[index]);
						if (temperatureCost && parameter == ClimateParameter.TEMPERATURE) {
							cost += Math.abs(clamped - shifted[index]);
						}
						shifted[index] = clamped;
					}
				}
				if (cost < bestCost && cave.biome().equals(lookup.biomeAt(box.region(), shifted, depth))) {
					bestCost = cost;
					best = new Spot(cave, box, sample.x(), sample.z(), radius, shift, phases);
				}
			}
		}
		return best;
	}

	/** The spot at a position, or null. */
	public Spot spotAt(double x, double z) {
		for (Spot spot : spots) {
			if (spot.contains(x, z)) {
				return spot;
			}
		}
		return null;
	}

	public List<Spot> spots() {
		return spots;
	}

	/** Estimated share of the land per guaranteed cave biome as vanilla forms it, before spots. */
	public Map<String, Double> naturalShares() {
		return naturalShares;
	}
}

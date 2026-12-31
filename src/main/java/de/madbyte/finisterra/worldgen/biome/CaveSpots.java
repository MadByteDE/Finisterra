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
 * Spots that get the climate of a guaranteed cave biome where vanilla forms too little of it, for choosing biomes only. Details:
 * docs/agents/biome-layout.md.
 */
public final class CaveSpots {
	public static final CaveSpots NONE = new CaveSpots(List.of(), Map.of());
	/** From this version on, a spot's temperature counts towards its cost. */
	public static final int TEMPERATURE_COST_SINCE_WORLDGEN_VERSION = 1;
	/** From this version on, cave biomes that mods place by functions of their own get spots ({@link CaveTarget#patch}). */
	public static final int PATCHES_SINCE_WORLDGEN_VERSION = 5;
	/** Vanilla's cave biomes begin at this depth; the surface lies around 0. */
	public static final float CAVE_DEPTH = 0.2F;
	/** Vanilla's depth of the bottom biomes (deep dark). */
	public static final float BOTTOM_DEPTH = 1.1F;
	/** Higher, bottom biomes formed wherever the natural depth nearly reached vanilla's. */
	private static final int BOTTOM_TOP_Y = -16;
	/** In blocks, with room for the biome's features and mobs. */
	private static final double SPOT_RADIUS = 64.0;
	/** Of the land, for a cave biome of default weight; below it, spots make up the difference (one at least). */
	private static final double MIN_LAND_SHARE = 0.015;
	/**
	 * For biomes that mods set in rare patches: one spot up to about island size 128. Above {@link #PATCH_GROWTH_LAND} (about island size
	 * 96) they grow with the island, up to {@link #SPOT_RADIUS}.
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
	/** Stands for high ground in the estimate, below which alone vanilla reaches the bottom biomes. */
	private static final float HIGHLAND_CONTINENTALNESS = 0.3F;
	/** Of {@link IslandShape#inlandShare}, so little of a spot is flooded. */
	private static final double MIN_INLAND_SHARE = 0.5;
	/** The radius varies by up to this share, so spots are no circles. */
	private static final double IRREGULARITY = 0.3;
	private static final int[] HARMONICS = {2, 3, 4};
	private static final long SEED_SALT = 0x2545F4914F6CDD1DL;

	/**
	 * @param target  the cave biome
	 * @param box     the climate the spot takes the cave into
	 * @param x       center in world coordinates
	 * @param z       likewise
	 * @param radius  mean radius in blocks
	 * @param shift   of the terrain-shaping parameters at the center, by ordinal
	 * @param phases  shape of the outline
	 */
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

		/** Deep enough, and for bottom spots not above {@link #BOTTOM_TOP_Y}. */
		public boolean appliesAt(float depth, int blockY) {
			boolean bottom = target.bottom();
			if (bottom && blockY > BOTTOM_TOP_Y) {
				return false;
			}
			return (bottom ? Math.max(depth, BOTTOM_DEPTH) : depth) >= CAVE_DEPTH;
		}

		/**
		 * Moves the climate of a block where the spot {@link #appliesAt} into its box, for choosing biomes.
		 *
		 * @param climate by {@link ClimateParameter} ordinal, changed in place
		 * @param depth   the terrain's depth
		 * @return the depth to choose with; bottom spots lift it, so their biome also forms under low land
		 */
		public float apply(float[] climate, float depth) {
			for (ClimateParameter parameter : ClimateParameter.values()) {
				int index = parameter.ordinal();
				climate[index] = parameter.shapesTerrain() ? climate[index] + shift[index] : box.climate().get(parameter).clamp(climate[index]);
			}
			return target.bottom() ? Math.max(depth, BOTTOM_DEPTH) : depth;
		}

		/** Aquifers stay dry there, as in vanilla's deep dark. */
		public boolean isDryBottom(int blockY) {
			return target.bottom() && blockY <= BOTTOM_TOP_Y;
		}
	}

	/** Of the spots of a cave biome: their radius and the share of the land they cover at least with the default weight. */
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

	/** Caves of the random tier never get spots, except bottom ones with {@link BiomeLayout.Config#bottomCaveSpot}. */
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

	/** On a grid, without the shore. */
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

	/** Samples per biome amid the caves, plus the guaranteed bottom biomes below high ground. */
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

	/** What weights above the default add comes last, so it takes no room from the other caves and leaves the usual spots in place. */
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

	/** Negative if the biome has enough. */
	private static int missingSpots(Extent extent, double abundance, int found, int landSamples, double spacing) {
		double spotSamples = Math.PI * extent.radius() * extent.radius() / (spacing * spacing);
		double usualSamples = Math.max(spotSamples, extent.landShare() * landSamples);
		double wantedSamples = Math.max(spotSamples, abundance * usualSamples);
		return (int) Math.min(MAX_SPOTS_PER_BIOME * Math.max(1.0, abundance), Math.ceil((wantedSamples - found) / spotSamples));
	}

	/** Fewer if they find no place. */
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

	/** As the biome source chooses with it, before caves. */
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
	 * The inland sample that needs the least shift, two full radii from all other spots; any land sample without inland ones. Cave boxes
	 * can overlap, so the lookup checks the result.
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

	/** Null outside the spots. */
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

	/** Estimated share of the land per guaranteed cave biome, before spots. */
	public Map<String, Double> naturalShares() {
		return naturalShares;
	}
}

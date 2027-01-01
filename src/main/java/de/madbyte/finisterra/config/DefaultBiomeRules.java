package de.madbyte.finisterra.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tiers follow the play value of a biome (blocks, mobs or structures of its own), weights the share of the island it should cover. */
public final class DefaultBiomeRules {
	/** A weight of 8 is about 1 % of the island. */
	public static final int DEFAULT_WEIGHT = 10;

	private static final List<String> REQUIRED = List.of(
			"plains", "forest", "dark_forest", "taiga", "snowy_plains", "desert", "savanna", "jungle", "badlands", "cherry_grove",
			"pale_garden", "mushroom_fields", "lush_caves", "dripstone_caves", "deep_dark", "sulfur_caves", "ice_caves");

	/** Swamps are not required: raising the erosion to the lowland they need builds spikes around them. */
	private static final List<String> STANDARD = List.of(
			"frozen_ocean", "snowy_slopes", "flower_forest", "meadow", "birch_forest", "bamboo_jungle", "swamp", "mangrove_swamp",
			"old_growth_spruce_taiga", "wooded_badlands", "eroded_badlands", "grove", "snowy_taiga", "savanna_plateau", "sparse_jungle",
			"old_growth_birch_forest", "dappled_forest");

	private static final List<String> RANDOM = List.of(
			// Peaks only where the terrain is high enough by itself; forcing them raises small islands.
			"stony_peaks", "frozen_peaks", "jagged_peaks",
			// Ice spikes also form within snowy plains; a cell of their own covers three times their share.
			"ice_spikes", "sunflower_plains", "old_growth_pine_taiga", "windswept_hills", "windswept_forest", "windswept_gravelly_hills",
			"windswept_savanna", "ocean", "cold_ocean", "lukewarm_ocean", "warm_ocean", "deep_ocean", "deep_cold_ocean", "deep_lukewarm_ocean",
			"deep_frozen_ocean", "river", "frozen_river", "beach", "snowy_beach", "stony_shore");

	/** Biomes that make the terrain rugged are rare; biomes for visual variety a little more frequent, and bare plains less. */
	private static final Map<String, Integer> WEIGHTS = Map.ofEntries(
			Map.entry("forest", 90), Map.entry("plains", 70), Map.entry("dark_forest", 55), Map.entry("taiga", 40),
			Map.entry("snowy_taiga", 40), Map.entry("desert", 40), Map.entry("birch_forest", 30), Map.entry("old_growth_birch_forest", 30),
			Map.entry("snowy_plains", 30), Map.entry("jungle", 30), Map.entry("bamboo_jungle", 25), Map.entry("wooded_badlands", 25),
			Map.entry("savanna", 20), Map.entry("sparse_jungle", 15), Map.entry("meadow", 30), Map.entry("pale_garden", 15),
			Map.entry("old_growth_spruce_taiga", 15), Map.entry("dappled_forest", 15), Map.entry("swamp", 40), Map.entry("badlands", 15),
			Map.entry("savanna_plateau", 12), Map.entry("mangrove_swamp", 30), Map.entry("sunflower_plains", 25),
			Map.entry("flower_forest", 20), Map.entry("grove", 8), Map.entry("snowy_slopes", 8), Map.entry("old_growth_pine_taiga", 8),
			Map.entry("cherry_grove", 15), Map.entry("eroded_badlands", 8), Map.entry("frozen_peaks", 5), Map.entry("ice_spikes", 2),
			Map.entry("windswept_forest", 5), Map.entry("jagged_peaks", 4), Map.entry("stony_peaks", 3), Map.entry("windswept_hills", 2),
			Map.entry("windswept_savanna", 2), Map.entry("windswept_gravelly_hills", 2), Map.entry("mushroom_fields", 1));

	/** Rare in normal worlds; guaranteeing them would force their special terrain onto every island (docs/agents/mod-compat.md). */
	private static final List<String> RARE_MOD_BIOMES = List.of("biomesoplenty:tropics", "biomesoplenty:origin_valley",
			"biomesoplenty:wintry_origin_valley",
			// A cell of lava lakes looks unnatural; like vanilla's peaks, only where the terrain is high enough by itself.
			"biomesoplenty:volcano",
			"regions_unexplored:old_growth_bayou", "regions_unexplored:ashen_woodland", "regions_unexplored:tropics", "regions_unexplored:alpha_grove",
			"regions_unexplored:fungal_fen", "regions_unexplored:arid_mountains", "biomeswevegone:red_rock_peaks");
	/**
	 * By share of the land in normal worlds. Flowers, wetlands and rare biomes that are neither forest nor bare land have more, so forests
	 * do not take over the island (docs/agents/mod-compat.md).
	 */
	private static final Map<String, Integer> MOD_WEIGHTS = new HashMap<>();

	static {
		modWeights("biomesoplenty", Map.of(
				5, List.of("dead_forest", "fungal_jungle", "old_growth_dead_forest", "wasteland_steppe", "moor"),
				7, List.of("auroral_garden", "ominous_woods", "forested_field"),
				8, List.of("volcanic_plains", "snowy_coniferous_forest", "rocky_shrubland", "pasture", "tundra", "dryland", "rocky_rainforest",
						"snowy_maple_woods", "grassland"),
				12, List.of("snowblossom_grove", "crag", "lush_savanna", "floodplain"),
				15, List.of("field", "wasteland", "shrubland", "highland", "prairie", "scrubland", "lush_desert", "fir_clearing", "muskeg",
						"mystic_grove", "jade_cliffs", "jacaranda_glade", "aspen_glade", "overgrown_greens", "woodland", "old_growth_woodland",
						"mediterranean_forest", "maple_woods", "subtropics", "seasonal_forest", "pumpkin_patch", "cold_desert", "snowy_fir_clearing"),
				// Wetlands have more than their share, as most islands have little lowland for them.
				20, List.of("wetland", "hot_springs", "bog", "marsh", "bayou", "redwood_forest", "coniferous_forest", "rainforest", "orchard"),
				30, List.of("lavender_field")));
		// Biolith mods: their replacements of vanilla biomes, measured with Biolith's own shares.
		modWeights("terrestria", Map.of(
				5, List.of("hemlock_treeline", "windswept_redwood_forest"),
				7, List.of("rainbow_rainforest", "dunes", "cypress_swamp", "snowy_hemlock_treeline"),
				8, List.of("dense_woodlands", "lush_redwood_forest", "caldera", "canyon", "lush_desert"),
				15, List.of("outback", "hemlock_rainforest", "snowy_hemlock_forest"),
				20, List.of("redwood_forest", "cypress_forest", "japanese_maple_forest")));
		modWeights("promenade", Map.of(
				7, List.of("glacarian_taiga"),
				8, List.of("cotton_sakura_grove"),
				15, List.of("carnelian_treeway"),
				20, List.of("blush_sakura_grove")));
		// Lithostitched mods: measured with Lithostitched's own regions. The names of Regions Unexplored before 0.6 as well (TerraBlender).
		modWeights("regions_unexplored", Map.of(
				// Rare caves: mostly one spot, and only where they are missing.
				3, List.of("prismachasm", "ancient_delta", "bioshroom_caves", "redstone_caves", "inferno"),
				5, List.of("pine_slopes", "magnolia_woodland", "windswept_maple_forest", "steppe"),
				7, List.of("spires", "towering_cliffs", "icy_heights", "chalk_cliffs", "sparse_redwoods", "redwoods", "old_growth_golden_boreal_taiga",
						"old_growth_boreal_taiga", "eucalyptus_forest", "cold_deciduous_forest", "barley_fields"),
				8, List.of("rainforest", "frozen_pine_taiga", "cold_boreal_taiga", "sparse_rainforest", "bamboo_forest", "golden_boreal_taiga"),
				12, List.of("orchard", "saguaro_desert", "joshua_desert", "wisteria_grove", "pumpkin_fields", "mountains"),
				15, List.of("dry_bushland", "grassland", "tundra", "shrubland", "clover_plains", "prairie", "rocky_meadow", "frozen_tundra",
						"highland_fields", "baobab_savanna", "mauve_hills", "willow_forest", "pine_taiga", "boreal_taiga", "outback", "old_growth_forest",
						"autumnal_maple_forest", "blackwood_taiga", "silver_birch_forest", "deciduous_forest"),
				// Wetlands have more than their share, as most islands have little lowland for them.
				20, List.of("marsh", "bayou", "fen", "flower_fields", "poppy_fields", "maple_forest", "temperate_grove")));
		// TerraBlender mods on 1.21.1; shore biomes have no cells and need no weight.
		modWeights("biomeswevegone", Map.of(
				5, List.of("cypress_wetlands", "sierra_badlands", "frosted_taiga", "bayou", "howling_peaks", "overgrowth_woodlands", "black_forest",
						"pale_bog", "white_mangrove_marshes", "canadian_shield"),
				7, List.of("atacama_outback", "firecracker_chaparral", "redwood_thicket", "rugged_badlands", "cika_woods", "red_rock_valley",
						"jacaranda_jungle", "sakura_grove", "mojave_desert", "tropical_rainforest", "fragment_jungle", "cypress_swamplands",
						"rose_fields"),
				8, List.of("shattered_glacier", "ebony_woods", "coniferous_forest", "windswept_desert", "enchanted_tangle", "araucaria_savanna"),
				15, List.of("amaranth_grassland", "forgotten_forest", "frosted_coniferous_forest", "aspen_boreal", "baobab_savanna",
						"weeping_witch_forest", "skyris_vale", "pumpkin_valley", "crimson_tundra", "crag_gardens", "zelkova_forest", "dacite_ridges"),
				20, List.of("allium_shrubland", "orchard", "coconino_meadow", "temperate_grove", "maple_taiga", "prairie", "ironwood_gour")));
		modWeights("ars_nouveau", Map.of(8, List.of("archwood_forest")));
		modWeights("ars_elemental", Map.of(
				3, List.of("vexing_caves"),
				5, List.of("flashing_forest"),
				7, List.of("flourishing_forest", "blazing_forest"),
				8, List.of("cascading_forest")));
		modWeights("integrateddynamics", Map.of(15, List.of("meneglin")));
	}

	private static final Map<String, BiomeTier> TIERS = new HashMap<>();
	private static final Map<String, Integer> PRIORITIES = new HashMap<>();
	/** From biome tags of mods and data packs; they win over ours. */
	private static volatile Map<String, Integer> tagWeights = Map.of();
	private static volatile Map<String, BiomeTier> tagTiers = Map.of();

	static {
		register(REQUIRED, BiomeTier.REQUIRED);
		register(STANDARD, BiomeTier.STANDARD);
		register(RANDOM, BiomeTier.RANDOM);
		RARE_MOD_BIOMES.forEach(biome -> TIERS.put(biome, BiomeTier.RANDOM));
	}

	private DefaultBiomeRules() {
	}

	public static BiomeRule ruleFor(String biome) {
		String vanillaName = vanillaName(biome);
		int weight;
		if (vanillaName != null) {
			weight = WEIGHTS.getOrDefault(vanillaName, DEFAULT_WEIGHT);
		} else {
			weight = RARE_MOD_BIOMES.contains(biome) ? BiomeRule.MIN_WEIGHT : MOD_WEIGHTS.getOrDefault(biome, DEFAULT_WEIGHT);
		}
		BiomeTier tier = tagTiers.getOrDefault(biome, TIERS.getOrDefault(biome, BiomeTier.STANDARD));
		return new BiomeRule(true, tier, tagWeights.getOrDefault(biome, weight));
	}

	public static void useTagRules(Map<String, Integer> weights, Map<String, BiomeTier> tiers) {
		tagWeights = Map.copyOf(weights);
		tagTiers = Map.copyOf(tiers);
	}

	/** Lower comes first when the island lacks room for every required biome. */
	public static int priority(String biome) {
		return PRIORITIES.getOrDefault(biome, Integer.MAX_VALUE);
	}

	private static String vanillaName(String biome) {
		return biome.startsWith("minecraft:") ? biome.substring("minecraft:".length()) : null;
	}

	private static void modWeights(String namespace, Map<Integer, List<String>> byWeight) {
		byWeight.forEach((weight, biomes) -> biomes.forEach(biome -> MOD_WEIGHTS.put(namespace + ":" + biome, weight)));
	}

	private static void register(List<String> biomes, BiomeTier tier) {
		for (String biome : biomes) {
			String id = "minecraft:" + biome;
			TIERS.put(id, tier);
			PRIORITIES.put(id, PRIORITIES.size());
		}
	}
}

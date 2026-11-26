package de.madbyte.finisterra.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Default rule of every vanilla overworld biome. Tiers follow the play value of a biome (blocks, mobs or structures of
 * its own); weights follow the share of the island it should cover. Other biomes (from mods) are standard with
 * {@link #DEFAULT_WEIGHT}. Biome ids as strings, e.g. {@code minecraft:plains}.
 */
public final class DefaultBiomeRules {
	/** A weight of 8 is about 1 % of the island. */
	public static final int DEFAULT_WEIGHT = 10;

	private static final List<String> REQUIRED = List.of(
			"plains", "forest", "dark_forest", "taiga", "snowy_plains", "desert", "savanna", "jungle", "badlands", "cherry_grove",
			"pale_garden", "mushroom_fields", "lush_caves", "dripstone_caves", "deep_dark", "sulfur_caves", "warm_ocean");

	/**
	 * In priority order: when the island lacks room, the last ones are left out first. Swamps need lowland, and raising the
	 * erosion to it builds spikes around them, so they are not required.
	 */
	private static final List<String> STANDARD = List.of(
			"frozen_ocean", "snowy_slopes", "flower_forest", "meadow", "birch_forest", "bamboo_jungle", "swamp", "mangrove_swamp",
			"old_growth_spruce_taiga", "wooded_badlands", "eroded_badlands", "grove", "snowy_taiga", "savanna_plateau", "sparse_jungle",
			"old_growth_birch_forest", "dappled_forest");

	private static final List<String> RANDOM = List.of(
			// Peaks only where the terrain is high enough by itself; forcing them raises small islands.
			"stony_peaks", "frozen_peaks", "jagged_peaks",
			// Ice spikes also form within snowy plains; a cell of their own covers three times their share.
			"ice_spikes", "sunflower_plains", "old_growth_pine_taiga", "windswept_hills", "windswept_forest", "windswept_gravelly_hills",
			"windswept_savanna", "ocean", "cold_ocean", "lukewarm_ocean", "deep_ocean", "deep_cold_ocean", "deep_lukewarm_ocean",
			"deep_frozen_ocean", "river", "frozen_river", "beach", "snowy_beach", "stony_shore");

	/** Biomes that make the terrain rugged are rare; biomes for visual variety a little more frequent. */
	private static final Map<String, Integer> WEIGHTS = Map.ofEntries(
			Map.entry("forest", 90), Map.entry("plains", 80), Map.entry("dark_forest", 55), Map.entry("taiga", 40),
			Map.entry("snowy_taiga", 40), Map.entry("desert", 40), Map.entry("birch_forest", 30), Map.entry("old_growth_birch_forest", 30),
			Map.entry("snowy_plains", 30), Map.entry("jungle", 30), Map.entry("bamboo_jungle", 25), Map.entry("wooded_badlands", 25),
			Map.entry("savanna", 20), Map.entry("sparse_jungle", 15), Map.entry("meadow", 15), Map.entry("pale_garden", 15),
			Map.entry("old_growth_spruce_taiga", 15), Map.entry("dappled_forest", 15), Map.entry("swamp", 15), Map.entry("badlands", 15),
			Map.entry("savanna_plateau", 12), Map.entry("mangrove_swamp", 12), Map.entry("sunflower_plains", 15),
			Map.entry("flower_forest", 15), Map.entry("grove", 8), Map.entry("snowy_slopes", 8), Map.entry("old_growth_pine_taiga", 8),
			Map.entry("cherry_grove", 8), Map.entry("eroded_badlands", 8), Map.entry("frozen_peaks", 5), Map.entry("ice_spikes", 5),
			Map.entry("windswept_forest", 5), Map.entry("jagged_peaks", 4), Map.entry("stony_peaks", 3), Map.entry("windswept_hills", 2),
			Map.entry("windswept_savanna", 2), Map.entry("windswept_gravelly_hills", 2), Map.entry("mushroom_fields", 1));

	private static final Map<String, BiomeTier> TIERS = new HashMap<>();
	private static final Map<String, Integer> PRIORITIES = new HashMap<>();

	static {
		register(REQUIRED, BiomeTier.REQUIRED);
		register(STANDARD, BiomeTier.STANDARD);
		register(RANDOM, BiomeTier.RANDOM);
	}

	private DefaultBiomeRules() {
	}

	public static BiomeRule ruleFor(String biome) {
		String vanillaName = vanillaName(biome);
		return new BiomeRule(true, TIERS.getOrDefault(biome, BiomeTier.STANDARD),
				vanillaName == null ? DEFAULT_WEIGHT : WEIGHTS.getOrDefault(vanillaName, DEFAULT_WEIGHT));
	}

	/** Whether the biome has a place in the default priority order; mod biomes have none. */
	public static boolean hasPriority(String biome) {
		return PRIORITIES.containsKey(biome);
	}

	/** Lower comes first when choosing which biomes of a tier get a guaranteed cell. */
	public static int priority(String biome) {
		return PRIORITIES.getOrDefault(biome, Integer.MAX_VALUE);
	}

	private static String vanillaName(String biome) {
		return biome.startsWith("minecraft:") ? biome.substring("minecraft:".length()) : null;
	}

	private static void register(List<String> biomes, BiomeTier tier) {
		for (String biome : biomes) {
			String id = "minecraft:" + biome;
			TIERS.put(id, tier);
			PRIORITIES.put(id, PRIORITIES.size());
		}
	}
}

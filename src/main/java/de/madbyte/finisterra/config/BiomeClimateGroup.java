package de.madbyte.finisterra.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rough climate of each vanilla overworld biome, for grouping biomes in commands and in the settings screen. */
public enum BiomeClimateGroup {
	SNOW("snowy_plains", "ice_spikes", "snowy_taiga", "snowy_slopes", "grove", "frozen_peaks", "jagged_peaks", "frozen_ocean",
			"deep_frozen_ocean", "frozen_river", "snowy_beach"),
	COLD("taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "windswept_hills", "windswept_gravelly_hills", "windswept_forest",
			"cold_ocean", "deep_cold_ocean"),
	TEMPERATE("plains", "sunflower_plains", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "pale_garden",
			"dappled_forest", "meadow", "cherry_grove", "swamp"),
	WARM("desert", "savanna", "savanna_plateau", "windswept_savanna", "badlands", "wooded_badlands", "eroded_badlands", "jungle",
			"sparse_jungle", "bamboo_jungle", "mangrove_swamp", "stony_peaks", "warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean"),
	/** Caves, mushroom fields, rivers, beaches, the plain oceans, and biomes this list does not know. */
	NEUTRAL("lush_caves", "dripstone_caves", "deep_dark", "sulfur_caves", "mushroom_fields", "river", "beach", "stony_shore", "ocean",
			"deep_ocean");

	private static final Map<String, BiomeClimateGroup> GROUPS = new HashMap<>();

	static {
		for (BiomeClimateGroup group : values()) {
			group.biomes.forEach(biome -> GROUPS.put("minecraft:" + biome, group));
		}
	}

	private final List<String> biomes;

	BiomeClimateGroup(String... biomes) {
		this.biomes = List.of(biomes);
	}

	public static boolean isVanilla(String biome) {
		return GROUPS.containsKey(biome);
	}

	public static BiomeClimateGroup of(String biome) {
		return GROUPS.getOrDefault(biome, NEUTRAL);
	}
}

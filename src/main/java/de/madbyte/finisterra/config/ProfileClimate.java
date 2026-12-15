package de.madbyte.finisterra.config;

import java.util.Map;
import java.util.function.Predicate;

/**
 * The climates a profile keeps (its field {@code climates}). Vanilla biomes are sorted by name ({@link BiomeClimateGroup}),
 * mod biomes by their own climate ({@link ModBiomeClimate}); humid and dry sort only mod biomes, vanilla ones are listed by
 * name. Neutral biomes and mod biomes without a climate always stay.
 */
enum ProfileClimate {
	SNOW(BiomeClimateGroup.SNOW),
	COLD(BiomeClimateGroup.COLD),
	TEMPERATE(BiomeClimateGroup.TEMPERATE),
	WARM(BiomeClimateGroup.WARM),
	WARM_HUMID(null, climate -> climate.group() == BiomeClimateGroup.WARM && climate.humid()),
	WARM_DRY(null, climate -> climate.group() == BiomeClimateGroup.WARM && climate.dry());

	/** The vanilla group, null where only mod biomes are sorted. */
	private final BiomeClimateGroup vanillaGroup;
	private final Predicate<ModBiomeClimate> modClimate;

	ProfileClimate(BiomeClimateGroup group) {
		this(group, climate -> climate.group() == group);
	}

	ProfileClimate(BiomeClimateGroup vanillaGroup, Predicate<ModBiomeClimate> modClimate) {
		this.vanillaGroup = vanillaGroup;
		this.modClimate = modClimate;
	}

	static boolean isNeutral(String biome, Map<String, ModBiomeClimate> modClimates) {
		return BiomeClimateGroup.isVanilla(biome) ? BiomeClimateGroup.of(biome) == BiomeClimateGroup.NEUTRAL : !modClimates.containsKey(biome);
	}

	boolean matches(String biome, Map<String, ModBiomeClimate> modClimates) {
		if (BiomeClimateGroup.isVanilla(biome)) {
			return BiomeClimateGroup.of(biome) == vanillaGroup;
		}
		ModBiomeClimate climate = modClimates.get(biome);
		return climate != null && modClimate.test(climate);
	}
}

package de.madbyte.finisterra.config;

import de.madbyte.finisterra.Finisterra;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** The climates a profile keeps. Neutral biomes and mod biomes without a climate always stay; only mod biomes can be humid or dry. */
enum ProfileClimate {
	SNOW(BiomeClimateGroup.SNOW),
	COLD(BiomeClimateGroup.COLD),
	TEMPERATE(BiomeClimateGroup.TEMPERATE),
	WARM(BiomeClimateGroup.WARM),
	WARM_HUMID(null, climate -> climate.group() == BiomeClimateGroup.WARM && climate.humid()),
	WARM_DRY(null, climate -> climate.group() == BiomeClimateGroup.WARM && climate.dry());

	/** Null where only mod biomes are sorted. */
	private final BiomeClimateGroup vanillaGroup;
	private final Predicate<ModBiomeClimate> modClimate;

	ProfileClimate(BiomeClimateGroup group) {
		this(group, climate -> climate.group() == group);
	}

	ProfileClimate(BiomeClimateGroup vanillaGroup, Predicate<ModBiomeClimate> modClimate) {
		this.vanillaGroup = vanillaGroup;
		this.modClimate = modClimate;
	}

	static Set<ProfileClimate> parse(List<String> names, String source) {
		Set<ProfileClimate> climates = EnumSet.noneOf(ProfileClimate.class);
		for (String name : names) {
			try {
				climates.add(valueOf(name.toUpperCase(Locale.ROOT)));
			} catch (IllegalArgumentException e) {
				Finisterra.LOGGER.warn("{}: unknown climate {}, ignored", source, name);
			}
		}
		return climates;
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

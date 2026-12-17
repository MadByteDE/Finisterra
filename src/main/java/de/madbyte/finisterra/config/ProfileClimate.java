package de.madbyte.finisterra.config;

import de.madbyte.finisterra.Finisterra;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

	/** @param source names the profile in the log, which lists unknown names */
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

package de.madbyte.finisterra.config;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Presets for the biome rules: the default rules, with the biomes outside the theme switched off. Every profile keeps the
 * {@link BiomeClimateGroup#NEUTRAL} biomes; the themed islands keep the oceans of their climate. Vanilla biomes are sorted
 * by name, mod biomes by their own climate ({@link ModBiomeClimate}); mod biomes without one count as neutral.
 */
public enum BiomeProfile {
	STANDARD(group -> true, climate -> true),
	NO_SNOW(group -> group != BiomeClimateGroup.SNOW, climate -> climate.group() != BiomeClimateGroup.SNOW),
	// Stony peaks have no snow, so temperate mountains do not hand their climate to some other biome.
	TEMPERATE(group -> group == BiomeClimateGroup.TEMPERATE, climate -> climate.group() == BiomeClimateGroup.TEMPERATE, "stony_peaks"),
	TROPICAL(group -> false, climate -> climate.group() == BiomeClimateGroup.WARM && climate.humid(), "jungle", "bamboo_jungle",
			"sparse_jungle", "mangrove_swamp", "swamp", "savanna", "stony_peaks", "warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean"),
	FROST(group -> group == BiomeClimateGroup.SNOW || group == BiomeClimateGroup.COLD,
			climate -> climate.group() == BiomeClimateGroup.SNOW || climate.group() == BiomeClimateGroup.COLD),
	WASTELAND(group -> false, climate -> climate.group() == BiomeClimateGroup.WARM && climate.dry(), "desert", "badlands",
			"wooded_badlands", "eroded_badlands", "savanna", "savanna_plateau", "windswept_savanna", "stony_peaks", "warm_ocean",
			"lukewarm_ocean", "deep_lukewarm_ocean");

	private final Predicate<BiomeClimateGroup> groups;
	private final Predicate<ModBiomeClimate> modClimates;
	private final Set<String> biomes;

	BiomeProfile(Predicate<BiomeClimateGroup> groups, Predicate<ModBiomeClimate> modClimates, String... biomes) {
		this.groups = groups;
		this.modClimates = modClimates;
		this.biomes = Arrays.stream(biomes).map(biome -> "minecraft:" + biome).collect(Collectors.toUnmodifiableSet());
	}

	/**
	 * @param modClimates climate of the mod biomes that have one
	 */
	public boolean allows(String biome, Map<String, ModBiomeClimate> modClimates) {
		if (!BiomeClimateGroup.isVanilla(biome)) {
			ModBiomeClimate climate = modClimates.get(biome);
			return climate == null || this.modClimates.test(climate);
		}
		BiomeClimateGroup group = BiomeClimateGroup.of(biome);
		return group == BiomeClimateGroup.NEUTRAL || groups.test(group) || biomes.contains(biome);
	}

	/** The default rule of every biome, enabled only if the profile allows it. */
	public Map<String, BiomeRule> rulesFor(Collection<String> biomeIds, Map<String, ModBiomeClimate> modClimates) {
		Map<String, BiomeRule> rules = new LinkedHashMap<>();
		biomeIds.forEach(biome -> rules.put(biome, DefaultBiomeRules.ruleFor(biome).withEnabled(allows(biome, modClimates))));
		return rules;
	}

	/** The profile whose rules equal these, if any; otherwise the rules were changed by hand. */
	public static Optional<BiomeProfile> matching(Map<String, BiomeRule> rules, Map<String, ModBiomeClimate> modClimates) {
		return Arrays.stream(values()).filter(profile -> profile.rulesFor(rules.keySet(), modClimates).equals(rules)).findFirst();
	}
}

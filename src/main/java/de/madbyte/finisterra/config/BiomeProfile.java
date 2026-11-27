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
 * {@link BiomeClimateGroup#NEUTRAL} biomes and the biomes of other mods; the themed islands keep the oceans of their climate.
 */
public enum BiomeProfile {
	STANDARD(group -> true),
	NO_SNOW(group -> group != BiomeClimateGroup.SNOW),
	// Stony peaks have no snow, so temperate mountains do not hand their climate to some other biome.
	TEMPERATE(group -> group == BiomeClimateGroup.TEMPERATE, "stony_peaks"),
	TROPICAL(group -> false, "jungle", "bamboo_jungle", "sparse_jungle", "mangrove_swamp", "swamp", "savanna", "stony_peaks", "warm_ocean",
			"lukewarm_ocean", "deep_lukewarm_ocean"),
	FROST(group -> group == BiomeClimateGroup.SNOW || group == BiomeClimateGroup.COLD),
	WASTELAND(group -> false, "desert", "badlands", "wooded_badlands", "eroded_badlands", "savanna", "savanna_plateau", "windswept_savanna",
			"stony_peaks", "warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean");

	private final Predicate<BiomeClimateGroup> groups;
	private final Set<String> biomes;

	BiomeProfile(Predicate<BiomeClimateGroup> groups, String... biomes) {
		this.groups = groups;
		this.biomes = Arrays.stream(biomes).map(biome -> "minecraft:" + biome).collect(Collectors.toUnmodifiableSet());
	}

	public boolean allows(String biome) {
		if (!BiomeClimateGroup.isVanilla(biome)) {
			return true;
		}
		BiomeClimateGroup group = BiomeClimateGroup.of(biome);
		return group == BiomeClimateGroup.NEUTRAL || groups.test(group) || biomes.contains(biome);
	}

	/** The default rule of every biome, enabled only if the profile allows it. */
	public Map<String, BiomeRule> rulesFor(Collection<String> biomeIds) {
		Map<String, BiomeRule> rules = new LinkedHashMap<>();
		biomeIds.forEach(biome -> rules.put(biome, DefaultBiomeRules.ruleFor(biome).withEnabled(allows(biome))));
		return rules;
	}

	/** The profile whose rules equal these, if any; otherwise the rules were changed by hand. */
	public static Optional<BiomeProfile> matching(Map<String, BiomeRule> rules) {
		return Arrays.stream(values()).filter(profile -> profile.rulesFor(rules.keySet()).equals(rules)).findFirst();
	}
}

package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Whether a biome appears, how surely and how much of it, see {@link DefaultBiomeRules}. */
public record BiomeRule(boolean enabled, BiomeTier tier, int weight) {
	public static final int MIN_WEIGHT = 1;
	public static final int MAX_WEIGHT = 100;

	public static final Codec<BiomeRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "enabled", true).forGetter(BiomeRule::enabled),
			SettingsCodecs.fieldWithDefault(BiomeTier.CODEC, "tier", BiomeTier.STANDARD).forGetter(BiomeRule::tier),
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_WEIGHT, MAX_WEIGHT), "weight", DefaultBiomeRules.DEFAULT_WEIGHT)
					.forGetter(BiomeRule::weight)
	).apply(instance, BiomeRule::new));

	public BiomeRule withEnabled(boolean newEnabled) {
		return new BiomeRule(newEnabled, tier, weight);
	}

	public BiomeRule withTier(BiomeTier newTier) {
		return new BiomeRule(enabled, newTier, weight);
	}

	public BiomeRule withWeight(int newWeight) {
		return new BiomeRule(enabled, tier, newWeight);
	}
}

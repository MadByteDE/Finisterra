package de.madbyte.finisterra.compat;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.DefaultBiomeRules;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/**
 * Biome tags with which mods and data packs set the default rule of a biome, over ours: {@code #finisterra:weight/<n>} and
 * {@code #finisterra:tier/required}, {@code standard} or {@code random}. The highest weight and the first tier in that order
 * win. They count for new worlds only, as a world stores its rules.
 */
public final class BiomeRuleTags {
	private static final String WEIGHT = Finisterra.MOD_ID + ":weight/";
	private static final String TIER = Finisterra.MOD_ID + ":tier/";
	/** A method reference, as the accessor's name equals that of the identifier accessor renamed in 26.x. */
	private static final Function<TagKey<Biome>, Identifier> TAG_ID = TagKey::location;

	private BiomeRuleTags() {
	}

	/** @param tags the biome ids of every biome tag, by tag id */
	static void use(Map<String, ? extends Collection<String>> tags) {
		Map<String, Integer> weights = new HashMap<>();
		Map<String, BiomeTier> tiers = new HashMap<>();
		tags.forEach((tag, biomes) -> {
			try {
				if (tag.startsWith(WEIGHT)) {
					int weight = Math.clamp(Integer.parseInt(tag.substring(WEIGHT.length())), BiomeRule.MIN_WEIGHT, BiomeRule.MAX_WEIGHT);
					biomes.forEach(biome -> weights.merge(biome, weight, Math::max));
				} else if (tag.startsWith(TIER)) {
					BiomeTier tier = BiomeTier.valueOf(tag.substring(TIER.length()).toUpperCase(Locale.ROOT));
					biomes.forEach(biome -> tiers.merge(biome, tier, (a, b) -> a.compareTo(b) <= 0 ? a : b));
				}
			} catch (IllegalArgumentException e) {
				Finisterra.LOGGER.warn("Ignoring the biome tag #{}: neither a weight nor a tier", tag);
			}
		});
		DefaultBiomeRules.useTagRules(weights, tiers);
	}

	/** The biome tags of registries whose tags are bound on loading (26.x). */
	static Map<String, List<String>> tagsOf(RegistryAccess registries) {
		Map<String, List<String>> tags = new HashMap<>();
		registries.lookupOrThrow(Registries.BIOME).listTags().forEach((HolderSet.Named<Biome> tag) -> tags.put(TAG_ID.apply(tag.key()).toString(),
				tag.stream().flatMap(biome -> biome.unwrapKey().stream()).map(key -> key.identifier().toString()).toList()));
		return tags;
	}
}

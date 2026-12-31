package de.madbyte.finisterra.config;

import de.madbyte.finisterra.Finisterra;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The biomes of the game a profile is applied in.
 *
 * @param ids         every biome
 * @param modClimates climate per mod biome that has one
 * @param tagMembers  biomes of a tag, by its id without {@code #}; empty for unknown tags
 */
public record InstalledBiomes(Collection<String> ids, Map<String, ModBiomeClimate> modClimates, Function<String, Collection<String>> tagMembers) {
	/**
	 * The biomes of ids and tags ({@code #c:is_desert}). An entry without a match is logged only if biomes of its namespace exist:
	 * then it is likely a typo, not a missing mod.
	 */
	Set<String> resolve(List<String> entries, String source) {
		Set<String> namespaces = ids.stream().map(BiomeTableModel::namespace).collect(Collectors.toSet());
		Set<String> biomes = new HashSet<>();
		for (String entry : entries) {
			Collection<String> matches = matches(entry);
			if (matches.isEmpty() && namespaces.contains(BiomeTableModel.namespace(withoutHash(entry)))) {
				Finisterra.LOGGER.warn("{}: {} matches no biome, ignored", source, entry);
			}
			biomes.addAll(matches);
		}
		return biomes;
	}

	private Collection<String> matches(String entry) {
		if (entry.startsWith("#")) {
			return tagMembers.apply(withoutHash(entry));
		}
		return ids.contains(entry) ? List.of(entry) : List.of();
	}

	private static String withoutHash(String entry) {
		return entry.startsWith("#") ? entry.substring(1) : entry;
	}
}

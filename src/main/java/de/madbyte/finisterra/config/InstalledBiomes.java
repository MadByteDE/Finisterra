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
 * @param modClimates the climate of each mod biome that has one
 * @param tagMembers  the biomes of a biome tag, by its id without {@code #}; empty for unknown tags
 */
public record InstalledBiomes(Collection<String> ids, Map<String, ModBiomeClimate> modClimates, Function<String, Collection<String>> tagMembers) {
	/**
	 * The biomes of the entries, ids and tags ({@code #c:is_desert}). An entry that matches none is named in the log if biomes
	 * of its namespace exist, as it is then likely a typo; entries of mods that are not installed stay quiet.
	 *
	 * @param source names the profile in the log
	 */
	Set<String> resolve(List<String> entries, String source) {
		Set<String> namespaces = ids.stream().map(InstalledBiomes::namespace).collect(Collectors.toSet());
		Set<String> biomes = new HashSet<>();
		for (String entry : entries) {
			Collection<String> matches = matches(entry);
			if (matches.isEmpty() && namespaces.contains(namespace(entry))) {
				Finisterra.LOGGER.warn("{}: {} matches no biome, ignored", source, entry);
			}
			biomes.addAll(matches);
		}
		return biomes;
	}

	private Collection<String> matches(String entry) {
		if (entry.startsWith("#")) {
			return tagMembers.apply(entry.substring(1));
		}
		return ids.contains(entry) ? List.of(entry) : List.of();
	}

	private static String namespace(String entry) {
		String id = entry.startsWith("#") ? entry.substring(1) : entry;
		int colon = id.indexOf(':');
		return colon < 0 ? "minecraft" : id.substring(0, colon);
	}
}

package de.madbyte.finisterra.config;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * The biome list of the settings screen without its widgets: one group per mod (vanilla first, then by mod name), in it
 * one section per {@link BiomeKind}, and the biomes sorted by name.
 */
public final class BiomeTableModel {
	public static final String VANILLA = "minecraft";

	/**
	 * @param cellWeight summed weight of the enabled biomes with cells, to compare with the whole island
	 */
	public record GroupSummary(int enabled, int total, int cellWeight) {
	}

	private final BiomeCatalog catalog;
	private final Map<String, Map<BiomeKind, List<String>>> groups = new LinkedHashMap<>();

	/**
	 * @param biomeNames displayed name of a biome, which the biomes are sorted by
	 * @param modNames   displayed name of the mod of a namespace
	 */
	public BiomeTableModel(BiomeCatalog catalog, Function<String, String> biomeNames, Function<String, String> modNames) {
		this.catalog = catalog;
		Comparator<String> vanillaFirst = Comparator.comparing((String namespace) -> !namespace.equals(VANILLA))
				.thenComparing(namespace -> modNames.apply(namespace).toLowerCase(Locale.ROOT));
		catalog.biomes().stream()
				.map(BiomeTableModel::namespace)
				.distinct()
				.sorted(vanillaFirst)
				.forEach(namespace -> groups.put(namespace, new EnumMap<>(BiomeKind.class)));
		catalog.biomes().stream()
				.sorted(Comparator.comparing(biome -> biomeNames.apply(biome).toLowerCase(Locale.ROOT)))
				.forEach(biome -> groups.get(namespace(biome)).computeIfAbsent(catalog.kind(biome), kind -> new ArrayList<>()).add(biome));
	}

	/** Namespaces in display order, each with its biomes per kind. */
	public Map<String, Map<BiomeKind, List<String>>> groups() {
		return groups;
	}

	public List<String> biomesOf(String namespace) {
		return groups.getOrDefault(namespace, Map.of()).values().stream().flatMap(List::stream).toList();
	}

	public GroupSummary summary(String namespace, Map<String, BiomeRule> rules) {
		List<String> biomes = biomesOf(namespace);
		int enabled = (int) biomes.stream().filter(biome -> rules.get(biome).enabled()).count();
		int cellWeight = biomes.stream()
				.filter(biome -> rules.get(biome).enabled() && catalog.hasCells(biome))
				.mapToInt(biome -> rules.get(biome).weight())
				.sum();
		return new GroupSummary(enabled, biomes.size(), cellWeight);
	}

	public static String namespace(String biome) {
		int colon = biome.indexOf(':');
		return colon < 0 ? VANILLA : biome.substring(0, colon);
	}
}

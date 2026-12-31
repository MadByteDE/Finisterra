package de.madbyte.finisterra.config;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the settings screen needs to know about the biomes of a finite world.
 *
 * @param biomes       all biomes of the parameter list, disabled ones included
 * @param kinds        the kind of every biome
 * @param withoutCells biomes that form on their own and never get cells (rivers, beaches, oceans, mushroom fields)
 * @param modClimates  the own climate of the mod biomes that have one
 */
public record BiomeCatalog(List<String> biomes, Map<String, BiomeKind> kinds, Set<String> withoutCells,
		Map<String, ModBiomeClimate> modClimates) {
	public BiomeCatalog {
		biomes = List.copyOf(biomes);
		kinds = Map.copyOf(kinds);
		withoutCells = Set.copyOf(withoutCells);
		modClimates = Map.copyOf(modClimates);
	}

	public BiomeKind kind(String biome) {
		return kinds.getOrDefault(biome, BiomeKind.SURFACE);
	}

	/** Surface biomes that cells can be assigned to; their weights share the island. */
	public boolean hasCells(String biome) {
		return !withoutCells.contains(biome) && kind(biome) != BiomeKind.CAVE;
	}

	/** Whether tier and weight apply: biomes with cells, and caves, which get spots where vanilla forms too little of them. */
	public boolean hasTierAndWeight(String biome) {
		return !withoutCells.contains(biome);
	}
}

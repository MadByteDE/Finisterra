package de.madbyte.finisterra.config;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The biomes of a finite world for the settings screen.
 *
 * @param biomes       all biomes, disabled ones included
 * @param kinds        kind per biome
 * @param withoutCells biomes that form on their own: rivers, beaches, oceans, mushroom fields
 * @param modClimates  climate per mod biome that has one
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

	public boolean hasCells(String biome) {
		return !withoutCells.contains(biome) && kind(biome) != BiomeKind.CAVE;
	}

	/** Caves too: they get spots where vanilla forms too little of them. */
	public boolean hasTierAndWeight(String biome) {
		return !withoutCells.contains(biome);
	}
}

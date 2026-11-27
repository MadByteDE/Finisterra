package de.madbyte.finisterra.config;

import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.level.biome.Climate;

/**
 * What the settings screen needs to know about the biomes of a finite world.
 *
 * @param biomes       all biomes of the parameter list, disabled ones included
 * @param kinds        the kind of every biome
 * @param withoutCells biomes that form on their own and never get cells (rivers, beaches, oceans, mushroom fields)
 * @param climates     the climate entries of each biome, as the parameter lists have them
 * @param modClimates  the own climate of the mod biomes that have one
 */
public record BiomeCatalog(List<String> biomes, Map<String, BiomeKind> kinds, Set<String> withoutCells,
		Map<String, List<Climate.ParameterPoint>> climates, Map<String, ModBiomeClimate> modClimates) {
	public BiomeCatalog {
		biomes = List.copyOf(biomes);
		kinds = Map.copyOf(kinds);
		withoutCells = Set.copyOf(withoutCells);
		climates = Map.copyOf(climates);
		modClimates = Map.copyOf(modClimates);
	}

	public BiomeKind kind(String biome) {
		return kinds.getOrDefault(biome, BiomeKind.SURFACE);
	}

	/** Surface biomes that cells can be assigned to; only they have a weight. */
	public boolean hasCells(String biome) {
		return !withoutCells.contains(biome) && kind(biome) != BiomeKind.CAVE;
	}

	/** Biomes with cells, and caves, which get spots where vanilla forms too little of them. */
	public boolean hasTier(String biome) {
		return !withoutCells.contains(biome);
	}
}

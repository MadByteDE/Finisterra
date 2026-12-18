package de.madbyte.finisterra.worldgen.biome;

import java.util.Set;

/**
 * Vanilla's windswept biomes: only the cores of their own cells keep rugged terrain, elsewhere they hand their climate to
 * other biomes. By id, so that tags of mods installed later cannot move a world's layout. Details: docs/agents/biome-layout.md.
 */
public final class WindsweptBiomes {
	public static final int SINCE_WORLDGEN_VERSION = 3;
	public static final Set<String> IDS = Set.of("minecraft:windswept_hills", "minecraft:windswept_gravelly_hills", "minecraft:windswept_forest",
			"minecraft:windswept_savanna");

	private WindsweptBiomes() {
	}
}

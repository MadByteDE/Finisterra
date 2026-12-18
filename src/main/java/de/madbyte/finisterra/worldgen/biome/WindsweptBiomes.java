package de.madbyte.finisterra.worldgen.biome;

import java.util.Set;

/**
 * Windswept biomes, those whose surface lies wholly in erosion band 5: only their own cells keep rugged terrain, elsewhere
 * they hand their climate to other biomes. A world stores them when it is created, so that mods changed later cannot move its
 * layout. Details: docs/agents/biome-layout.md.
 */
public final class WindsweptBiomes {
	public static final int SINCE_WORLDGEN_VERSION = 3;
	/** Vanilla's, for worlds created before the list was stored. */
	public static final Set<String> VANILLA = Set.of("minecraft:windswept_hills", "minecraft:windswept_gravelly_hills", "minecraft:windswept_forest",
			"minecraft:windswept_savanna");

	private WindsweptBiomes() {
	}
}

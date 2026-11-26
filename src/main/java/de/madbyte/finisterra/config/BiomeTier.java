package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** How surely a biome appears on the island. */
public enum BiomeTier {
	/** Always gets a cell, if the island has terrain that fits it. */
	REQUIRED,
	/** Gets a cell while the island has room left after the required biomes. */
	STANDARD,
	/** Never guaranteed; only appears by its weight. */
	RANDOM;

	public static final Codec<BiomeTier> CODEC = SettingsCodecs.enumCodec(BiomeTier.class);
}

package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How many biomes the island shows. Each biome gets this many island cells on average; where the island has too few for all
 * standard biomes, a draw by weight chooses which of them it shows, see {@code GuaranteedTargets}.
 */
public enum BiomeVariety {
	FEWEST(9.0),
	FEWER(6.0),
	NORMAL(4.0),
	MORE(2.0),
	MOST(1.5);

	public static final Codec<BiomeVariety> CODEC = SettingsCodecs.enumCodec(BiomeVariety.class);

	private final double cellsPerBiome;

	BiomeVariety(double cellsPerBiome) {
		this.cellsPerBiome = cellsPerBiome;
	}

	public double cellsPerBiome() {
		return cellsPerBiome;
	}
}

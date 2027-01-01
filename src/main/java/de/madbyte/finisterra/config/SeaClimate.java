package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How warm the sea is, which decides its biomes. The ranges end just inside a band of vanilla's temperature parameter: frozen up to -0.45,
 * cold to -0.15, temperate to 0.2, lukewarm to 0.55, then warm. Details: docs/agents/biome-layout.md.
 */
public enum SeaClimate {
	/** Follows the coasts and turns temperate towards the world edge. */
	AUTOMATIC(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY),
	COLD(-0.8F, -0.16F),
	TEMPERATE(-0.44F, 0.5F),
	WARM(0.21F, 0.9F),
	MIXED(-0.75F, 0.9F);

	public static final Codec<SeaClimate> CODEC = SettingsCodecs.enumCodec(SeaClimate.class);

	private final float coldest;
	private final float warmest;

	SeaClimate(float coldest, float warmest) {
		this.coldest = coldest;
		this.warmest = warmest;
	}

	public float coldest() {
		return coldest;
	}

	public float warmest() {
		return warmest;
	}

	public float clamp(float temperature) {
		return Math.clamp(temperature, coldest, warmest);
	}
}

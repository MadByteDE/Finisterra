package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** How warm the sea is, which decides its biomes. Details: docs/agents/biome-layout.md. */
public enum SeaClimate {
	/** Follows the coasts and turns temperate towards the world edge. */
	AUTOMATIC(0.0F, 0.0F),
	COLD(-0.9F, 0.0F),
	TEMPERATE(-0.45F, 0.5F),
	WARM(0.1F, 0.95F),
	MIXED(-0.75F, 0.9F);

	public static final Codec<SeaClimate> CODEC = SettingsCodecs.enumCodec(SeaClimate.class);

	private final float coldest;
	private final float warmest;

	SeaClimate(float coldest, float warmest) {
		this.coldest = coldest;
		this.warmest = warmest;
	}

	/** The range of vanilla's temperature parameter: frozen up to -0.45, cold to -0.15, temperate to 0.2, lukewarm to 0.55, then warm. */
	public float coldest() {
		return coldest;
	}

	public float warmest() {
		return warmest;
	}
}

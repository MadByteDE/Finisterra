package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How many rock formations a world has: scales the frequency of the structure sets in {@code #finisterra:rock_formations}.
 * Vanilla compares one random value per cell with the frequency, so fewer keeps a part of the normal places and more adds
 * to them.
 */
public enum RockFrequency {
	OFF(0.0F),
	FEWER(0.5F),
	NORMAL(1.0F),
	MORE(1.75F),
	MOST(2.5F);

	public static final Codec<RockFrequency> CODEC = SettingsCodecs.enumCodec(RockFrequency.class);

	private final float factor;

	RockFrequency(float factor) {
		this.factor = factor;
	}

	/** Multiplies the frequency of each set, which stays at most 1. */
	public float factor() {
		return factor;
	}
}

package de.madbyte.finisterra.config;

import com.mojang.datafixers.util.Either;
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
	MORE(1.75F);

	public static final Codec<RockFrequency> CODEC = SettingsCodecs.enumCodec(RockFrequency.class);
	/** Also reads on and off, as test builds of 1.1.0 stored them. */
	static final Codec<RockFrequency> STORED_CODEC = Codec.either(CODEC, Codec.BOOL)
			.xmap(value -> value.map(frequency -> frequency, on -> on ? NORMAL : OFF), Either::left);

	private final float factor;

	RockFrequency(float factor) {
		this.factor = factor;
	}

	/** Multiplies the frequency of each set, which stays at most 1. */
	public float factor() {
		return factor;
	}
}

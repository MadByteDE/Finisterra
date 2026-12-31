package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** Scales the frequency of the structure sets in {@code #finisterra:rock_formations}: fewer keeps a part of the normal places, more adds to them. */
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

	public float factor() {
		return factor;
	}
}

package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How often stretches of coast keep vanilla's cliffs instead of the island's smoothing: the threshold of the cliff noise,
 * which tall coasts lower, so mountains at the sea break off more often than low land.
 */
public enum CoastalCliffs {
	OFF(Float.NaN),
	FEWER(0.7F),
	NORMAL(0.6F),
	MORE(0.5F);

	public static final Codec<CoastalCliffs> CODEC = SettingsCodecs.enumCodec(CoastalCliffs.class);

	private final float threshold;

	CoastalCliffs(float threshold) {
		this.threshold = threshold;
	}

	/** The cliff noise (0 … 1) from which a stretch of low coast fades into a cliff. */
	public float threshold() {
		return threshold;
	}
}

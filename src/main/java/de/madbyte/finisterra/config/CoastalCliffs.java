package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How often stretches of coast break off as cliffs and how tall their walls stand: the threshold of the cliff noise, which
 * tall coasts lower, so mountains at the sea break off more often than low land.
 *
 * @param minTopY lowest top of a wall (y), where taller land is cut to a plateau; lower land keeps its height
 * @param maxTopY highest top of a wall, along the fine coast noise
 */
public enum CoastalCliffs {
	OFF(Float.NaN, 0.0, 0.0),
	FEWER(0.75F, 70.0, 82.0),
	NORMAL(0.6F, 78.0, 94.0),
	MORE(0.45F, 86.0, 106.0);

	public static final Codec<CoastalCliffs> CODEC = SettingsCodecs.enumCodec(CoastalCliffs.class);

	private final float threshold;
	private final double minTopY;
	private final double maxTopY;

	CoastalCliffs(float threshold, double minTopY, double maxTopY) {
		this.threshold = threshold;
		this.minTopY = minTopY;
		this.maxTopY = maxTopY;
	}

	public double minTopY() {
		return minTopY;
	}

	public double maxTopY() {
		return maxTopY;
	}

	/** The cliff noise (0 … 1) from which a stretch of low coast fades into a cliff. */
	public float threshold() {
		return threshold;
	}
}

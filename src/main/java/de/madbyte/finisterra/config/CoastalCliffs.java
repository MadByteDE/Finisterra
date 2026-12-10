package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How often and how high stretches of coast break off as cliffs: the threshold of the cliff noise, which tall coasts lower, so
 * mountains at the sea break off more often than low land, and the height and steepness of the face.
 *
 * @param minTopY  lowest top of a face (y); lower land stays as it is
 * @param maxTopY  highest top of a face, along the fine coast noise
 * @param faceFall blocks the face falls per block
 */
public enum CoastalCliffs {
	OFF(Float.NaN, 0.0, 0.0, 0.0),
	FEWER(0.7F, 68.0, 80.0, 1.2),
	NORMAL(0.55F, 74.0, 96.0, 2.0),
	MORE(0.4F, 80.0, 110.0, 3.0);

	public static final Codec<CoastalCliffs> CODEC = SettingsCodecs.enumCodec(CoastalCliffs.class);

	private final float threshold;
	private final double minTopY;
	private final double maxTopY;
	private final double faceFall;

	CoastalCliffs(float threshold, double minTopY, double maxTopY, double faceFall) {
		this.threshold = threshold;
		this.minTopY = minTopY;
		this.maxTopY = maxTopY;
		this.faceFall = faceFall;
	}

	public double minTopY() {
		return minTopY;
	}

	public double maxTopY() {
		return maxTopY;
	}

	public double faceFall() {
		return faceFall;
	}

	/** The cliff noise (0 … 1) from which a stretch of low coast fades into a cliff. */
	public float threshold() {
		return threshold;
	}
}

package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** How much of the island lakes and rivers take: which inland depressions are raised to land, and where valleys are narrowed. */
public enum InlandWater {
	FEWEST(0.04F, 0.012, 0.04F, 0.012, 1.0F),
	LESS(-0.03F, 0.007, -0.01F, 0.009, 1.0F),
	NORMAL(-0.11F, 0.0035, -0.06F, 0.0055, 1.0F),
	MORE(-0.3F, 0.00175, -0.13F, 0.003, 0.5F),
	/** Vanilla's lakes and rivers as they are. */
	MOST(Float.NEGATIVE_INFINITY, 0.0, Float.NEGATIVE_INFINITY, 0.0, 0.0F);

	public static final Codec<InlandWater> CODEC = SettingsCodecs.enumCodec(InlandWater.class);
	/** From this {@code worldgen_version} on, every level leaves less inland water (1.1.0 had too much). */
	public static final int TUNED_SINCE_WORLDGEN_VERSION = 2;

	private final float firstDepressionsBelow;
	private final double firstValleyGradient;
	private final float depressionsBelow;
	private final double valleyGradient;
	private final float lowlandShare;

	/**
	 * @param firstDepressionsBelow as below, before {@link #TUNED_SINCE_WORLDGEN_VERSION}
	 * @param firstValleyGradient   likewise
	 * @param depressionsBelow      smoothed continentalness below which large depressions are raised to land, without the gentle shore
	 * @param valleyGradient        weirdness change per block below which river valleys are narrowed
	 * @param lowlandShare          how far all depressions are lifted towards lowland, with the gentle shore
	 */
	InlandWater(float firstDepressionsBelow, double firstValleyGradient, float depressionsBelow, double valleyGradient,
			float lowlandShare) {
		this.firstDepressionsBelow = firstDepressionsBelow;
		this.firstValleyGradient = firstValleyGradient;
		this.depressionsBelow = depressionsBelow;
		this.valleyGradient = valleyGradient;
		this.lowlandShare = lowlandShare;
	}

	public float depressionsBelow(int worldgenVersion) {
		return worldgenVersion >= TUNED_SINCE_WORLDGEN_VERSION ? depressionsBelow : firstDepressionsBelow;
	}

	public float lowlandShare() {
		return lowlandShare;
	}

	public double valleyGradient(int worldgenVersion) {
		return worldgenVersion >= TUNED_SINCE_WORLDGEN_VERSION ? valleyGradient : firstValleyGradient;
	}
}

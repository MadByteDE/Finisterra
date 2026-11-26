package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** How much of the island lakes and rivers take: which inland depressions are raised to land, and where valleys are narrowed. */
public enum InlandWater {
	LESS(-0.03F, 0.007),
	NORMAL(-0.11F, 0.0035),
	MORE(-0.3F, 0.00175);

	public static final Codec<InlandWater> CODEC = SettingsCodecs.enumCodec(InlandWater.class);

	private final float depressionsBelow;
	private final double valleyGradient;

	/**
	 * @param depressionsBelow smoothed continentalness below which large depressions inland are raised to land
	 * @param valleyGradient   weirdness change per block below which river valleys are narrowed
	 */
	InlandWater(float depressionsBelow, double valleyGradient) {
		this.depressionsBelow = depressionsBelow;
		this.valleyGradient = valleyGradient;
	}

	public float depressionsBelow() {
		return depressionsBelow;
	}

	public double valleyGradient() {
		return valleyGradient;
	}
}

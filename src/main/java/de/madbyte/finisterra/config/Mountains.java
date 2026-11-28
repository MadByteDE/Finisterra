package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/**
 * How much of the island is mountains and how much flat land: moves the mean erosion the island is normalized to, which
 * vanilla's terrain follows from mountains (low) to flat land (high).
 */
public enum Mountains {
	FEWEST(0.225F),
	FEWER(0.125F),
	NORMAL(0.025F),
	MORE(-0.075F),
	MOST(-0.175F);

	public static final Codec<Mountains> CODEC = SettingsCodecs.enumCodec(Mountains.class);

	private final float erosionShift;

	Mountains(float erosionShift) {
		this.erosionShift = erosionShift;
	}

	/** Added to the mean erosion the island is normalized to. */
	public float erosionShift() {
		return erosionShift;
	}
}

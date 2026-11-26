package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** Where the island is cold and where it is warm. North is negative z, west negative x. */
public enum ClimateLayout {
	/** Cold and warm regions at random. */
	RANDOM,
	NORTH_SOUTH,
	WEST_EAST,
	COLD_CENTER,
	WARM_CENTER,
	/** Cold heights, warmer downhill. */
	COLD_HEIGHTS,
	WARM_HEIGHTS;

	public static final Codec<ClimateLayout> CODEC = SettingsCodecs.enumCodec(ClimateLayout.class);
}

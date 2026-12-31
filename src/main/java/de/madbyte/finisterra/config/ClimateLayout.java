package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;

/** North is negative z, west negative x. */
public enum ClimateLayout {
	RANDOM,
	NORTH_SOUTH,
	WEST_EAST,
	COLD_CENTER,
	WARM_CENTER,
	COLD_HEIGHTS,
	WARM_HEIGHTS;

	public static final Codec<ClimateLayout> CODEC = SettingsCodecs.enumCodec(ClimateLayout.class);
}

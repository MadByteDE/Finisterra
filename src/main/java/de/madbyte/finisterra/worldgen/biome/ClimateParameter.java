package de.madbyte.finisterra.worldgen.biome;

import java.util.Arrays;
import java.util.List;

/** The horizontal parameters of the biome lookup; depth is left to vanilla. */
public enum ClimateParameter {
	TEMPERATURE(false),
	HUMIDITY(false),
	CONTINENTALNESS(true),
	EROSION(true),
	WEIRDNESS(true);

	public static final List<ClimateParameter> TERRAIN_SHAPING = Arrays.stream(values()).filter(ClimateParameter::shapesTerrain).toList();
	public static final int COUNT = values().length;

	private final boolean shapesTerrain;

	ClimateParameter(boolean shapesTerrain) {
		this.shapesTerrain = shapesTerrain;
	}

	/** These are only shifted around cell cores, so the terrain (rivers included) stays vanilla elsewhere. */
	public boolean shapesTerrain() {
		return shapesTerrain;
	}
}

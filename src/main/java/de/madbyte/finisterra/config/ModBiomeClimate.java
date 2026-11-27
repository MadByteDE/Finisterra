package de.madbyte.finisterra.config;

/**
 * The own climate of a mod biome, which sorts it into a climate group for commands and profiles. Caves, oceans and linear
 * biomes have none and count as {@link BiomeClimateGroup#NEUTRAL}.
 *
 * @param snowy tagged {@code #c:is_snowy} by its mod; snow on the ground does not follow from the temperature alone
 */
public record ModBiomeClimate(float baseTemperature, float downfall, boolean snowy) {
	/** Biomes in between count as humid and as dry, like vanilla's stony peaks, which both themed profiles keep. */
	private static final float HUMID_FROM = 0.2F;
	private static final float DRY_BELOW = 0.4F;

	public BiomeClimateGroup group() {
		return snowy ? BiomeClimateGroup.SNOW : BiomeClimateGroup.ofBaseTemperature(baseTemperature);
	}

	public boolean humid() {
		return downfall >= HUMID_FROM;
	}

	public boolean dry() {
		return downfall < DRY_BELOW;
	}
}

package de.madbyte.finisterra.config;

/**
 * Caves, oceans and linear biomes have none and count as {@link BiomeClimateGroup#NEUTRAL}.
 *
 * @param baseTemperature vanilla's scale: it snows below 0.15
 * @param downfall        0 dry to 1 humid
 * @param snowy           tagged {@code #c:is_snowy}; the temperature alone does not tell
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

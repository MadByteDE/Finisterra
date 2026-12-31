package de.madbyte.finisterra.worldgen.biome;

/** Vanilla values of the climate parameters, before the island changes them. */
@FunctionalInterface
public interface TerrainSampler {
	float sample(ClimateParameter parameter, double x, double z);

	/** By {@link ClimateParameter} ordinal. */
	default float[] sampleAll(double x, double z) {
		float[] values = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			values[parameter.ordinal()] = sample(parameter, x, z);
		}
		return values;
	}
}

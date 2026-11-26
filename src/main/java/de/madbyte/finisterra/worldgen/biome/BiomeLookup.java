package de.madbyte.finisterra.worldgen.biome;

/** The surface biome the lookup of a region selects for climate values by {@link ClimateParameter} ordinal. */
@FunctionalInterface
public interface BiomeLookup {
	String biomeAt(int region, float[] climate);
}

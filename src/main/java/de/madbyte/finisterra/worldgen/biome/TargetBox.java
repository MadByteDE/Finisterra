package de.madbyte.finisterra.worldgen.biome;

/** A climate box of a target with the biome region whose lookup selects the biome there; region 0 is vanilla. */
public record TargetBox(int region, ClimateBox climate) {
	public static final int VANILLA_REGION = 0;
}

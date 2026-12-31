package de.madbyte.finisterra.worldgen.biome;

/** The vanilla terrain of a world: its climate, and the surface height that follows from it. */
public record TerrainModel(TerrainSampler climate, SurfaceHeight surface) {
}

package de.madbyte.finisterra.worldgen.biome;

/** What the biome layout knows about the vanilla terrain of a world: its climate, and the surface height that follows from it. */
public record TerrainModel(TerrainSampler climate, SurfaceHeight surface) {
}

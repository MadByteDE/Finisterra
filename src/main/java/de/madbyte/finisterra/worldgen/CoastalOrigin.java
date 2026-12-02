package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** The chunk that vanilla's spawn search starts from in a finite world: one on a beach, see {@link CoastalSpawn}. */
public final class CoastalOrigin {
	/** Beaches lie a few blocks above sea level, where their surface biome is. */
	private static final int SURFACE_ABOVE_SEA = 3;

	private CoastalOrigin() {
	}

	/** Empty for other worlds, with the coastal spawn switched off, or without a beach; vanilla's search stays then. */
	public static Optional<ChunkPos> find(NoiseBasedChunkGenerator generator, RandomState randomState, long seed) {
		if (!(generator.getBiomeSource() instanceof FiniteBiomeSource source) || !source.settings().coastalSpawn()) {
			return Optional.empty();
		}
		NoiseGeneratorSettings terrain = ((TerrainSettingsAccess) (Object) generator).finisterra$terrainSettings().value();
		int surfaceQuart = QuartPos.fromBlock(terrain.seaLevel() + SURFACE_ABOVE_SEA);
		// First: on 26.x, compiling the climate sampler creates the layout, which the seeded island shape comes from (1.21.1
		// created it when the random state was wired to the seed).
		VersionCompat.BiomeAt biomes = VersionCompat.biomes(source, VersionCompat.cachingClimateSampler(randomState));
		Optional<BiomeLayout> layout = source.layouts().current();
		if (layout.isEmpty()) {
			return Optional.empty();
		}
		Predicate<CoastalSpawn.Point> isBeach = point -> biomes.at(QuartPos.fromBlock(point.x()), surfaceQuart, QuartPos.fromBlock(point.z()))
				.is(BiomeTags.IS_BEACH);
		LevelHeightAccessor heights = LevelHeightAccessor.create(terrain.noiseSettings().minY(), terrain.noiseSettings().height());
		List<CoastalSpawn.Point> candidates = CoastalSpawn.candidates(layout.get().shape(), seed);
		Optional<CoastalSpawn.Point> spawn = CoastalSpawn.pick(candidates, isBeach,
				(x, z) -> VersionCompat.firstFreeHeight(generator, x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, randomState), terrain.seaLevel());
		if (spawn.isEmpty()) {
			Finisterra.LOGGER.info("No beach on the island, keeping the vanilla spawn");
			return Optional.empty();
		}
		Finisterra.LOGGER.info("Spawn on a beach at {}, {} (candidate {} of {})", spawn.get().x(), spawn.get().z(),
				candidates.indexOf(spawn.get()) + 1, candidates.size());
		return Optional.of(new ChunkPos(spawn.get().x() >> 4, spawn.get().z() >> 4));
	}
}

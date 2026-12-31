package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.world.WorldBounds;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** Keeps structures away from the wrap seam, where they would be cut in half, and fades icebergs out before the ocean margin. */
public final class SeamFilter {
	/** Largest vanilla structure reach (jigsaw structures, 128 blocks). */
	public static final int SEAM_CLEARANCE_BLOCKS = 128;
	/** Icebergs shrink over this distance instead of ending in a cut. */
	private static final int ICEBERG_FADE_BLOCKS = 48;

	private SeamFilter() {
	}

	public static boolean isNearSeam(ChunkGenerator generator, ChunkPos chunk) {
		return FiniteBiomeSource.settingsOf(generator)
				.filter(settings -> !allowsStructureStart(settings, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()))
				.isPresent();
	}

	public static boolean allowsStructureStart(FiniteWorldSettings settings, int chunkMiddleX, int chunkMiddleZ) {
		return new WorldBounds(settings.worldBlocks()).distanceToEdge(chunkMiddleX, chunkMiddleZ) >= SEAM_CLEARANCE_BLOCKS;
	}

	/** 1 well inside the island area, 0 in the ocean margin. */
	public static double icebergScale(FiniteWorldSettings settings, int x, int z) {
		double marginBlocks = settings.oceanMarginChunks() * 16.0;
		double distanceToEdge = new WorldBounds(settings.worldBlocks()).distanceToEdge(x, z);
		return Interpolation.smoothstep((distanceToEdge - marginBlocks) / ICEBERG_FADE_BLOCKS);
	}
}

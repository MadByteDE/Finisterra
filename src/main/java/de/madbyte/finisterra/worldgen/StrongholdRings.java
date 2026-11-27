package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.world.WorldBounds;

import java.util.SplittableRandom;

import net.minecraft.world.level.ChunkPos;

/**
 * Concentric ring structures (strongholds) get a single start at a random spot, on land or under the sea: vanilla's first
 * ring would put three of them under any island. The start keeps clear of the world edge, as a stronghold reaches about
 * 112 blocks from it and pieces beyond the edge would be missing.
 */
public final class StrongholdRings {
	/**
	 * Largest distance of the start from the island center, so that the way from a coastal spawn stays within twice
	 * vanilla's (about 2800 blocks) even on the largest islands; smaller worlds are limited by their edge instead.
	 */
	private static final double MAX_DISTANCE_FROM_CENTER_BLOCKS = 1500.0;

	private StrongholdRings() {
	}

	public static ChunkPos singleStart(WorldBounds bounds, long seed) {
		SplittableRandom random = new SplittableRandom(seed);
		double reach = Math.min(bounds.halfSize() - SeamFilter.SEAM_CLEARANCE_BLOCKS, MAX_DISTANCE_FROM_CENTER_BLOCKS);
		double x;
		double z;
		do {
			x = (2.0 * random.nextDouble() - 1.0) * reach;
			z = (2.0 * random.nextDouble() - 1.0) * reach;
		} while (Math.hypot(x, z) > MAX_DISTANCE_FROM_CENTER_BLOCKS);
		return new ChunkPos((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
	}
}

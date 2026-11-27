package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.List;

/**
 * A cave biome that spots guarantee below the land (see {@link CaveSpots}), with its climate boxes.
 *
 * @param bottom whether it only forms at the bottom of the world (deep dark), where vanilla needs high ground above
 */
public record CaveTarget(String biome, List<TargetBox> boxes, BiomeTier tier, boolean bottom) {
	public CaveTarget {
		if (boxes.isEmpty()) {
			throw new IllegalArgumentException("Cave target " + biome + " needs at least one climate box");
		}
		boxes = List.copyOf(boxes);
	}
}

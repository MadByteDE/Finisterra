package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.DefaultBiomeRules;

import java.util.List;

/**
 * A cave biome that spots guarantee below the land, see {@link CaveSpots}.
 *
 * @param biome  biome id
 * @param boxes  its climate
 * @param tier   how surely it appears
 * @param weight how much of it spots add, compared to {@link DefaultBiomeRules#DEFAULT_WEIGHT}
 * @param bottom only forms at the bottom of the world (deep dark), where vanilla needs high ground above
 * @param patch  set by its mod in rare patches, so it gets few, small spots
 */
public record CaveTarget(String biome, List<TargetBox> boxes, BiomeTier tier, int weight, boolean bottom, boolean patch) {
	public CaveTarget {
		if (boxes.isEmpty()) {
			throw new IllegalArgumentException("Cave target " + biome + " needs at least one climate box");
		}
		boxes = List.copyOf(boxes);
	}

	double abundance() {
		return (double) weight / DefaultBiomeRules.DEFAULT_WEIGHT;
	}
}

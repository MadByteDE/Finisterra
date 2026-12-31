package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.DefaultBiomeRules;

import java.util.List;

/**
 * A cave biome that spots guarantee below the land (see {@link CaveSpots}), with its climate boxes.
 *
 * @param weight how much of it spots add, compared to {@link DefaultBiomeRules#DEFAULT_WEIGHT}
 * @param bottom whether it only forms at the bottom of the world (deep dark), where vanilla needs high ground above
 * @param patch  whether its mod only sets it in rare patches of its own, so that it gets few, small spots
 */
public record CaveTarget(String biome, List<TargetBox> boxes, BiomeTier tier, int weight, boolean bottom, boolean patch) {
	public CaveTarget {
		if (boxes.isEmpty()) {
			throw new IllegalArgumentException("Cave target " + biome + " needs at least one climate box");
		}
		boxes = List.copyOf(boxes);
	}

	/** The weight as a factor on the usual amount; weights above the default add nothing. */
	double abundance() {
		return Math.min(1.0, (double) weight / DefaultBiomeRules.DEFAULT_WEIGHT);
	}
}

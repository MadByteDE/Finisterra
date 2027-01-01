package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.List;

/**
 * A biome that cells can be assigned to.
 *
 * @param biome     biome id
 * @param boxes     surface climate, the box allowing the most terrain variety first
 * @param weight    share of the island compared to the others
 * @param tier      how surely it gets a cell
 * @param windswept see {@link WindsweptBiomes}
 * @param inHollow  whether it gets a {@link HollowSpot} instead of cells
 */
public record BiomeTarget(String biome, List<TargetBox> boxes, int weight, BiomeTier tier, boolean windswept, boolean inHollow) {
	public BiomeTarget {
		if (boxes.isEmpty()) {
			throw new IllegalArgumentException("Biome target " + biome + " needs at least one climate box");
		}
		boxes = List.copyOf(boxes);
	}

	public BiomeTarget(String biome, List<TargetBox> boxes, int weight, BiomeTier tier) {
		this(biome, boxes, weight, tier, false, false);
	}

	public BiomeTarget onlyInHollow() {
		return new BiomeTarget(biome, boxes, weight, tier, windswept, true);
	}
}

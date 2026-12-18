package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.List;

/**
 * A biome that cells can be assigned to, with its surface climate boxes, the one allowing the most terrain variety first.
 *
 * @param windswept whether it is one of the world's {@link WindsweptBiomes}
 */
public record BiomeTarget(String biome, List<TargetBox> boxes, int weight, BiomeTier tier, boolean windswept) {
	public BiomeTarget {
		if (boxes.isEmpty()) {
			throw new IllegalArgumentException("Biome target " + biome + " needs at least one climate box");
		}
		boxes = List.copyOf(boxes);
	}

	public BiomeTarget(String biome, List<TargetBox> boxes, int weight, BiomeTier tier) {
		this(biome, boxes, weight, tier, false);
	}
}

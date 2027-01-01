package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A biome that cells can be assigned to.
 *
 * @param biome        biome id
 * @param boxes        surface climate, the box allowing the most terrain variety first
 * @param weight       share of the island compared to the others
 * @param tier         how surely it gets a cell
 * @param windswept    see {@link WindsweptBiomes}
 * @param aroundHollow the biome around it if it gets a {@link HollowSpot} instead of cells, empty for none; null with cells
 */
public record BiomeTarget(String biome, List<TargetBox> boxes, int weight, BiomeTier tier, boolean windswept,
		@Nullable String aroundHollow) {
	public BiomeTarget {
		if (boxes.isEmpty()) {
			throw new IllegalArgumentException("Biome target " + biome + " needs at least one climate box");
		}
		boxes = List.copyOf(boxes);
	}

	public BiomeTarget(String biome, List<TargetBox> boxes, int weight, BiomeTier tier) {
		this(biome, boxes, weight, tier, false, null);
	}
}

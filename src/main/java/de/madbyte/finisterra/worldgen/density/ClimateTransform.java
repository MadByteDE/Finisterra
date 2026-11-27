package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.island.IslandShape;

/**
 * Applies the biome layout to a climate parameter of the terrain, and the island to continentalness (coastal profile,
 * mushroom islets) and erosion (coastal lowland).
 */
public record ClimateTransform(ClimateParameter parameter, BiomeLayout layout) implements ColumnTransform {
	@Override
	public ValueFunction column(int blockX, int blockZ) {
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		IslandShape shape = layout.shape();
		return switch (parameter) {
			case CONTINENTALNESS -> {
				double position = shape.coastPosition(blockX, blockZ);
				double islet = shape.isletDepth(blockX, blockZ);
				yield value -> shape.continentalness(layout.climate(parameter, value, cell), position, islet);
			}
			case EROSION -> {
				double position = shape.coastPosition(blockX, blockZ);
				yield shape.isClearOfCoast(position)
						? value -> layout.climate(parameter, value, cell)
						: value -> shape.erosion(layout.climate(parameter, value, cell), position);
			}
			default -> value -> layout.climate(parameter, value, cell);
		};
	}
}

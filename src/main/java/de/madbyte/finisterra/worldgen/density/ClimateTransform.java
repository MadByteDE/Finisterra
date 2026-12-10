package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.island.IslandShape;

/**
 * Applies the biome layout to a climate parameter of the terrain, and the island to continentalness (coastal profile,
 * mushroom islets) and erosion (coastal lowland). The other roles serve the terrain's height and factor in the land rise,
 * which blend between the shoreline and inland instead of following the profile, see {@code FiniteNoiseSettings}.
 */
public record ClimateTransform(ClimateParameter parameter, Role role, BiomeLayout layout) implements ColumnTransform {
	public enum Role {
		/** The climate the world sees. */
		PROFILE,
		/** The profile's continentalness, at most at beach height. */
		SHORE,
		/** The layout's climate without the coast. */
		INLAND,
		/** {@link IslandShape#riseWeight}, whatever the input. */
		RISE,
		/** {@link IslandShape#cliffNoise}, whatever the input. */
		CLIFF,
		/** {@link IslandShape#cliffDetail}, whatever the input. */
		CLIFF_DETAIL,
		/** {@link IslandShape#cliffOffset}, whatever the input. */
		CLIFF_OFFSET
	}

	@Override
	public ValueFunction column(int blockX, int blockZ) {
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		IslandShape shape = layout.shape();
		return switch (role) {
			case PROFILE -> profile(blockX, blockZ, cell, shape);
			case SHORE -> {
				ValueFunction profile = profile(blockX, blockZ, cell, shape);
				yield value -> Math.min(profile.apply(value), IslandShape.BEACH_CONTINENTALNESS);
			}
			case INLAND -> value -> layout.climate(parameter, value, cell);
			case CLIFF -> {
				float noise = (float) shape.cliffNoise(blockX, blockZ);
				yield value -> noise;
			}
			case CLIFF_DETAIL -> {
				float detail = (float) shape.cliffDetail(blockX, blockZ);
				yield value -> detail;
			}
			case CLIFF_OFFSET -> {
				float offset = (float) shape.cliffOffset(blockX, blockZ);
				yield value -> offset;
			}
			case RISE -> {
				float weight = (float) shape.riseWeight(shape.coastPosition(blockX, blockZ));
				yield value -> weight;
			}
		};
	}

	private ValueFunction profile(int blockX, int blockZ, BiomeLayout.CellLookup cell, IslandShape shape) {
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

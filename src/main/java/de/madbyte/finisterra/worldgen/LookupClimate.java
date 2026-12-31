package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;

import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Climate;

/**
 * The region and climate a biome is chosen with, which differ from the terrain's: the terrain shift of cell cores
 * ({@link BiomeLayout#biomeShiftCorrection}), ocean biomes off the coast and the cave spots below the surface.
 *
 * @param climate by {@link ClimateParameter} ordinal
 */
record LookupClimate(int region, float[] climate, float depth, boolean windsweptCell) {
	static LookupClimate at(BiomeLayout layout, int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		int blockX = QuartPos.toBlock(quartX);
		int blockZ = QuartPos.toBlock(quartZ);
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		float[] climate = unquantized(point);
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			climate[parameter.ordinal()] += layout.biomeShiftCorrection(parameter, cell);
		}
		int continentalness = ClimateParameter.CONTINENTALNESS.ordinal();
		climate[continentalness] = layout.shape().biomeContinentalness(climate[continentalness], cell.coastPosition());
		float depth = Climate.unquantizeCoord(point.depth());
		int region = layout.region(cell);
		CaveSpots.Spot spot = layout.caveSpots().spotAt(blockX, blockZ);
		int blockY = QuartPos.toBlock(quartY);
		// A cave spot keeps the region of its biome, which can differ from the land above.
		if (spot != null && spot.appliesAt(depth, blockY)) {
			depth = spot.apply(climate, depth);
			region = spot.box().region();
		}
		return new LookupClimate(region, climate, depth, layout.isWindsweptCell(cell));
	}

	/** The climate as the terrain has it. */
	static float[] unquantized(Climate.TargetPoint point) {
		long[] quantized = {point.temperature(), point.humidity(), point.continentalness(), point.erosion(), point.weirdness()};
		float[] climate = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			climate[parameter.ordinal()] = Climate.unquantizeCoord(quantized[parameter.ordinal()]);
		}
		return climate;
	}
}

package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;

import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Climate;

/**
 * The climate a biome is chosen with. Differs from the terrain's by the shift of cell cores ({@link
 * BiomeLayout#biomeShiftCorrection}), ocean biomes off the coast and cave spots.
 *
 * @param region        biome region whose lookup decides
 * @param climate       by {@link ClimateParameter} ordinal
 * @param depth         0 at the surface
 * @param windsweptCell whether windswept biomes may appear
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
		climate[continentalness] = layout.shape().biomeContinentalness(climate[continentalness], cell.coastPosition(), cell.shallowSea());
		if (climate[continentalness] <= BiomeParameters.SEA_MAX_CONTINENTALNESS) {
			// Right at the coast the water still has the temperature of the land.
			climate[ClimateParameter.TEMPERATURE.ordinal()] = layout.seaClimate().clamp(climate[ClimateParameter.TEMPERATURE.ordinal()]);
		}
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

	static float[] unquantized(Climate.TargetPoint point) {
		long[] quantized = {point.temperature(), point.humidity(), point.continentalness(), point.erosion(), point.weirdness()};
		float[] climate = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			climate[parameter.ordinal()] = Climate.unquantizeCoord(quantized[parameter.ordinal()]);
		}
		return climate;
	}
}

package de.madbyte.finisterra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.structure.StructureSet;
//? if >=26.1 {
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.SpawnTargetPoint;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
//?}

import org.junit.jupiter.api.Test;

/**
 * Vanilla records that our code builds or matches by position: a new, renamed or reordered component fails here instead
 * of compiling with swapped arguments. After an update, check every use of the record before changing the list.
 */
class VanillaRecordsTest {
	//? if >=26.1 {
	private static final Map<Class<?>, List<String>> COMPONENTS = Map.of(
			NoiseRouter.class, List.of("temperature", "vegetation", "continents", "erosion", "depth", "ridges", "chunkSurfaceLevel", "finalDensity"),
			//? if >26.3 {
			NoiseGeneratorSettings.class, List.of("noiseSettings", "defaultFluid", "noiseRouter", "materialRule", "spawnTarget",
			//?} else {
			/*NoiseGeneratorSettings.class, List.of("noiseSettings", "defaultBlock", "defaultFluid", "noiseRouter", "materialRule", "spawnTarget",
			*///?}
					"seaLevel", "disableMobGeneration", "aquifers", "useLegacyRandomSource", "debugFunctions"),
			Aquifer.Config.class, List.of("barrierNoise", "fluidLevelFloodednessNoise", "fluidLevelSpreadNoise", "lavaNoise", "exclusion", "surfaceLevel"),
			SpawnTargetPoint.class, List.of("parameters"),
			Climate.ParameterPoint.class, List.of("temperature", "humidity", "continentalness", "erosion", "depth", "weirdness", "offset"),
			StructureSet.class, List.of("structures", "placement"),
			RangeChoiceFunction.class, List.of("input", "minInclusive", "maxExclusive", "whenInRange", "whenOutOfRange"),
			BinaryFunction.class, List.of("type", "left", "right"),
			CacheFunction.class, List.of("input"),
			DensityVolume.class, List.of("sizeX", "sizeY", "sizeZ", "minBlockX", "minBlockY", "minBlockZ", "stepBlockX", "stepBlockY", "stepBlockZ"));
	//?} else {
	/*private static final Map<Class<?>, List<String>> COMPONENTS = Map.of(
			NoiseRouter.class, List.of("barrierNoise", "fluidLevelFloodednessNoise", "fluidLevelSpreadNoise", "lavaNoise", "temperature", "vegetation",
					"continents", "erosion", "depth", "ridges", "initialDensityWithoutJaggedness", "finalDensity", "veinToggle", "veinRidged", "veinGap"),
			NoiseGeneratorSettings.class, List.of("noiseSettings", "defaultBlock", "defaultFluid", "noiseRouter", "surfaceRule", "spawnTarget",
					"seaLevel", "disableMobGeneration", "aquifersEnabled", "oreVeinsEnabled", "useLegacyRandomSource"),
			Climate.ParameterPoint.class, List.of("temperature", "humidity", "continentalness", "erosion", "depth", "weirdness", "offset"),
			StructureSet.class, List.of("structures", "placement"));
	*///?}

	@Test
	void componentsAreUnchanged() {
		COMPONENTS.forEach((type, expected) -> {
			List<String> actual = Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
			assertEquals(expected, actual, type.getName());
		});
	}
}

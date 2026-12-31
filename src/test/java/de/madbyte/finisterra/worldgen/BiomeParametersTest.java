package de.madbyte.finisterra.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.madbyte.finisterra.config.FiniteWorldSettings;

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

import org.junit.jupiter.api.Test;

class BiomeParametersTest {
	private static final Function<ResourceKey<Biome>, String> ID_OF = key -> key.identifier().toString();
	private static final List<Climate.ParameterList<ResourceKey<Biome>>> VANILLA = List.of(WorldStabilityTest.overworld());

	@Test
	void theSeaKeepsItsOceansOnlyIfAllAreDisabled() {
		Set<String> oceans = biomes(VANILLA).stream().filter(biome -> biome.endsWith("ocean")).collect(Collectors.toSet());
		assertEquals(oceans, enabledOceans(oceans));

		oceans.remove("minecraft:cold_ocean");
		assertEquals(Set.of("minecraft:cold_ocean"), enabledOceans(oceans));
	}

	@Test
	void disabledOceansGoToOnesOfTheSameDepth() {
		assertEquals(deepEntries(VANILLA), deepEntries(withDisabled(Set.of("minecraft:cold_ocean"))));
	}

	@Test
	void disabledBeachesBecomeLand() {
		Set<String> beaches = Set.of("minecraft:beach", "minecraft:snowy_beach", "minecraft:stony_shore");
		assertEquals(oceanEntries(VANILLA), oceanEntries(withDisabled(beaches)));
	}

	private static long deepEntries(List<Climate.ParameterList<ResourceKey<Biome>>> regions) {
		return BiomeParameters.entries(regions).filter(entry -> ID_OF.apply(entry.getSecond()).startsWith("minecraft:deep_")
				&& ID_OF.apply(entry.getSecond()).endsWith("ocean")).count();
	}

	private static long oceanEntries(List<Climate.ParameterList<ResourceKey<Biome>>> regions) {
		return BiomeParameters.entries(regions).filter(entry -> ID_OF.apply(entry.getSecond()).endsWith("ocean")).count();
	}

	private static List<Climate.ParameterList<ResourceKey<Biome>>> withDisabled(Set<String> biomes) {
		return BiomeParameters.withoutDisabledBiomes(VANILLA, ID_OF, FiniteWorldSettings.DEFAULT.withBiomesDisabled(biomes),
				BiomeParameters.LINEAR_BIOMES);
	}

	private static Set<String> enabledOceans(Set<String> disabled) {
		return biomes(withDisabled(disabled)).stream().filter(biome -> biome.endsWith("ocean")).collect(Collectors.toSet());
	}

	private static Set<String> biomes(List<Climate.ParameterList<ResourceKey<Biome>>> regions) {
		return BiomeParameters.entries(regions).map(entry -> ID_OF.apply(entry.getSecond())).collect(Collectors.toSet());
	}
}

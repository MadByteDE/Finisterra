package de.madbyte.finisterra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import java.util.Map;

import org.junit.jupiter.api.Test;

class FiniteWorldSettingsTest {
	@Test
	void missingFieldsTakeTheDefaultsAndNewFieldsStayOff() {
		FiniteWorldSettings settings = decode("{\"island_size_chunks\": 64}");

		FiniteWorldSettings expected = FiniteWorldSettings.DEFAULT;
		assertEquals(new FiniteWorldSettings(64, expected.oceanMarginChunks(), expected.islandRoundness(), FiniteWorldSettings.LEGACY_OUTLINE_DEFORMATION,
				expected.headlandReach(), FiniteWorldSettings.automaticBiomeCellChunks(64), expected.climateLayout(), expected.seaClimate(),
				expected.mountains(), expected.inlandWater(), expected.biomeVariety(), expected.wrapping(), expected.coastalSpawn(), RockFrequency.OFF,
				expected.guaranteeStructures(), expected.unguaranteedStructures(), expected.singleBiome(), Map.of(), expected.biomeRules(),
				FiniteWorldSettings.FIRST_WORLDGEN_VERSION), settings);
	}

	@Test
	void everyFieldIsWritten() {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, FiniteWorldSettings.DEFAULT).getOrThrow().getAsJsonObject();

		assertEquals(20, json.size());
		assertEquals(6, json.get("biome_cell_size_chunks").getAsInt());
	}

	@Test
	void valuesOutsideTheirRangeAreRejected() {
		assertTrue(FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"island_size_chunks\": 8}")).isError());
	}

	@Test
	void biomesWithoutARuleTakeTheDefaultRule() {
		BiomeRule plains = FiniteWorldSettings.DEFAULT.ruleFor("minecraft:plains");

		assertEquals(BiomeTier.REQUIRED, plains.tier());
		assertEquals(BiomeTier.STANDARD, FiniteWorldSettings.DEFAULT.ruleFor("othermod:grove").tier());
	}

	@Test
	void theWorldGrowsByHalfTheDeformationOnEachSide() {
		assertEquals(111 + 2 * 12, FiniteWorldSettings.DEFAULT.worldChunks());
	}

	private static FiniteWorldSettings decode(String json) {
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}
}

package de.madbyte.finisterra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import org.junit.jupiter.api.Test;

class FiniteWorldSettingsTest {
	@Test
	void missingFieldsTakeTheDefaultsAndNewFieldsStayOff() {
		FiniteWorldSettings settings = decode("{\"island_size_chunks\": 64}");

		FiniteWorldSettings expected = FiniteWorldSettings.DEFAULT;
		assertEquals(new FiniteWorldSettings(64, expected.oceanMarginChunks(), expected.islandRoundness(), expected.outlineDeformation(),
				expected.headlandReach(), FiniteWorldSettings.automaticBiomeCellChunks(64), expected.climateLayout(), expected.mountains(),
				expected.inlandWater(), expected.biomeVariety(), expected.wrapping(), expected.coastalSpawn(), RockFrequency.OFF, expected.guaranteeStructures(),
				expected.unguaranteedStructures(), expected.singleBiome(), expected.biomeRules()), settings);
	}

	@Test
	void rockFormationsReadOnAndOffOfTestBuilds() {
		assertEquals(RockFrequency.NORMAL, decode("{\"rock_formations\": true}").rockFormations());
		assertEquals(RockFrequency.FEWER, decode("{\"rock_formations\": \"fewer\"}").rockFormations());
	}

	@Test
	void everyFieldIsWritten() {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, FiniteWorldSettings.DEFAULT).getOrThrow().getAsJsonObject();

		assertEquals(17, json.size());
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
		assertEquals(120 + 2 * 16, FiniteWorldSettings.DEFAULT.worldChunks());
	}

	private static FiniteWorldSettings decode(String json) {
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}
}

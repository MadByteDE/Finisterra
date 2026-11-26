package de.madbyte.finisterra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import org.junit.jupiter.api.Test;

class FiniteWorldSettingsTest {
	@Test
	void missingFieldsTakeTheDefaults() {
		FiniteWorldSettings settings = decode("{\"island_size_chunks\": 64}");

		FiniteWorldSettings expected = FiniteWorldSettings.DEFAULT;
		assertEquals(new FiniteWorldSettings(64, expected.oceanMarginChunks(), expected.islandRoundness(), expected.outlineDeformation(),
				expected.headlandReach()), settings);
	}

	@Test
	void everyFieldIsWritten() {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, FiniteWorldSettings.DEFAULT).getOrThrow().getAsJsonObject();

		assertEquals(5, json.size());
	}

	@Test
	void valuesOutsideTheirRangeAreRejected() {
		assertTrue(FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"island_size_chunks\": 8}")).isError());
	}

	@Test
	void theWorldGrowsByHalfTheDeformationOnEachSide() {
		assertEquals(120 + 2 * 16, FiniteWorldSettings.DEFAULT.worldChunks());
	}

	private static FiniteWorldSettings decode(String json) {
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}
}

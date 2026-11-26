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

		assertEquals(new FiniteWorldSettings(64, FiniteWorldSettings.DEFAULT.oceanMarginChunks()), settings);
	}

	@Test
	void everyFieldIsWritten() {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, FiniteWorldSettings.DEFAULT).getOrThrow().getAsJsonObject();

		assertTrue(json.has("island_size_chunks"));
		assertTrue(json.has("ocean_margin_chunks"));
	}

	@Test
	void valuesOutsideTheirRangeAreRejected() {
		assertTrue(FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"island_size_chunks\": 8}")).isError());
	}

	private static FiniteWorldSettings decode(String json) {
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}
}

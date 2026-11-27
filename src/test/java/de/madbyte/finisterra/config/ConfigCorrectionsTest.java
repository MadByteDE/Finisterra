package de.madbyte.finisterra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import java.util.List;

import org.junit.jupiter.api.Test;

class ConfigCorrectionsTest {
	@Test
	void wrongValuesAreCorrectedOneByOne() {
		JsonObject json = JsonParser.parseString("""
				{
				  "island_size_chunks": 8,
				  "island_roundness": "round",
				  "climate_layout": "sideways",
				  "mountains": "more",
				  "islandsize": 64,
				  "biomes": {
				    "minecraft:plains": {"weight": 500},
				    "minecraft:desert": {"tier": "always"},
				    "minecraft:forest": {"enabled": false}
				  }
				}
				""").getAsJsonObject();

		List<String> messages = ConfigCorrections.apply(json);

		FiniteWorldSettings settings = FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(FiniteWorldSettings.MIN_ISLAND_CHUNKS, settings.islandChunks());
		assertEquals(FiniteWorldSettings.DEFAULT.islandRoundness(), settings.islandRoundness());
		assertEquals(FiniteWorldSettings.DEFAULT.climateLayout(), settings.climateLayout());
		assertEquals(Mountains.MORE, settings.mountains());
		assertEquals(BiomeRule.MAX_WEIGHT, settings.biomeRules().get("minecraft:plains").weight());
		assertNull(settings.biomeRules().get("minecraft:desert"));
		assertFalse(settings.biomeRules().get("minecraft:forest").enabled());
		assertEquals(6, messages.size(), messages.toString());
	}
}

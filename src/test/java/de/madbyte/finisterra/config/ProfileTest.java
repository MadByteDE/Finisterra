package de.madbyte.finisterra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class ProfileTest {
	private static final List<String> BIOMES = List.of("minecraft:plains", "minecraft:snowy_plains", "minecraft:jungle", "minecraft:river",
			"minecraft:deep_dark", "othermod:glade", "othermod:jungle", "othermod:unknown");
	private static final Map<String, ModBiomeClimate> MOD_CLIMATES = Map.of("othermod:glade", new ModBiomeClimate(0.6F, 0.8F, false),
			"othermod:jungle", new ModBiomeClimate(0.95F, 0.9F, false));
	private static final InstalledBiomes INSTALLED = new InstalledBiomes(BIOMES, MOD_CLIMATES,
			tag -> tag.equals("c:is_cold") ? List.of("minecraft:snowy_plains") : List.of());
	private static final FiniteWorldSettings START = FiniteWorldSettings.DEFAULT.withExplicitRules(BIOMES);

	private static FiniteWorldSettings apply(String json) {
		Profile profile = Profile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
		return profile.apply(START, INSTALLED, "test");
	}

	@Test
	void climatesKeepNeutralBiomesAndSortModBiomes() {
		FiniteWorldSettings tropical = apply("""
				{"climates": ["warm_humid"], "enable_biomes": ["minecraft:jungle"]}""");

		assertTrue(tropical.ruleFor("minecraft:jungle").enabled());
		assertFalse(tropical.ruleFor("minecraft:plains").enabled());
		assertTrue(tropical.ruleFor("minecraft:river").enabled());
		assertTrue(tropical.ruleFor("minecraft:deep_dark").enabled());
		assertFalse(tropical.ruleFor("othermod:glade").enabled());
		assertTrue(tropical.ruleFor("othermod:jungle").enabled());
		assertTrue(tropical.ruleFor("othermod:unknown").enabled());
	}

	@Test
	void settingsOverlayTheStartAndRulesMergeByField() {
		FiniteWorldSettings applied = apply("""
				{"disable_biomes": ["#c:is_cold"], "settings": {"island_size_chunks": 48, "inland_water": "less", "island_roundness": 500,
				"worldgen_version": 0, "biomes": {"minecraft:plains": {"weight": 3}}}}""");

		assertFalse(applied.ruleFor("minecraft:snowy_plains").enabled());
		assertEquals(48, applied.islandChunks());
		assertEquals(FiniteWorldSettings.automaticBiomeCellChunks(48), applied.biomeCellChunks());
		assertEquals(InlandWater.LESS, applied.inlandWater());
		assertEquals(FiniteWorldSettings.MAX_ISLAND_ROUNDNESS, applied.islandRoundness());
		assertEquals(FiniteWorldSettings.CURRENT_WORLDGEN_VERSION, applied.worldgenVersion());
		assertEquals(START.ruleFor("minecraft:plains").withWeight(3), applied.ruleFor("minecraft:plains"));
	}

	@Test
	void anEmptyProfileKeepsTheStart() {
		assertEquals(START, apply("{}"));
	}
}

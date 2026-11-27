package de.madbyte.finisterra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class BiomeProfileTest {
	private static final List<String> BIOMES = List.of("minecraft:plains", "minecraft:snowy_plains", "minecraft:jungle", "minecraft:river",
			"minecraft:deep_dark", "othermod:glade", "othermod:jungle", "othermod:unknown");

	private static final Map<String, ModBiomeClimate> MOD_CLIMATES = Map.of("othermod:glade", new ModBiomeClimate(0.6F, 0.8F, false),
			"othermod:jungle", new ModBiomeClimate(0.95F, 0.9F, false));

	@Test
	void themedProfilesKeepNeutralBiomesAndSortModBiomesByClimate() {
		Map<String, BiomeRule> tropical = BiomeProfile.TROPICAL.rulesFor(BIOMES, MOD_CLIMATES);

		assertTrue(tropical.get("minecraft:jungle").enabled());
		assertFalse(tropical.get("minecraft:plains").enabled());
		assertFalse(tropical.get("minecraft:snowy_plains").enabled());
		assertTrue(tropical.get("minecraft:river").enabled());
		assertTrue(tropical.get("minecraft:deep_dark").enabled());
		assertFalse(tropical.get("othermod:glade").enabled());
		assertTrue(tropical.get("othermod:jungle").enabled());
		assertTrue(tropical.get("othermod:unknown").enabled());
	}

	@Test
	void rulesChangedByHandMatchNoProfile() {
		Map<String, BiomeRule> rules = new HashMap<>(BiomeProfile.FROST.rulesFor(BIOMES, MOD_CLIMATES));
		assertEquals(Optional.of(BiomeProfile.FROST), BiomeProfile.matching(rules, MOD_CLIMATES));

		rules.computeIfPresent("minecraft:snowy_plains", (biome, rule) -> rule.withWeight(rule.weight() + 1));
		assertEquals(Optional.empty(), BiomeProfile.matching(rules, MOD_CLIMATES));
	}
}

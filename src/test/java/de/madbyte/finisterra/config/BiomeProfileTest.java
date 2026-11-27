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
			"minecraft:deep_dark", "othermod:glade");

	@Test
	void themedProfilesKeepNeutralAndModBiomes() {
		Map<String, BiomeRule> tropical = BiomeProfile.TROPICAL.rulesFor(BIOMES);

		assertTrue(tropical.get("minecraft:jungle").enabled());
		assertFalse(tropical.get("minecraft:plains").enabled());
		assertFalse(tropical.get("minecraft:snowy_plains").enabled());
		assertTrue(tropical.get("minecraft:river").enabled());
		assertTrue(tropical.get("minecraft:deep_dark").enabled());
		assertTrue(tropical.get("othermod:glade").enabled());
	}

	@Test
	void rulesChangedByHandMatchNoProfile() {
		Map<String, BiomeRule> rules = new HashMap<>(BiomeProfile.FROST.rulesFor(BIOMES));
		assertEquals(Optional.of(BiomeProfile.FROST), BiomeProfile.matching(rules));

		rules.computeIfPresent("minecraft:snowy_plains", (biome, rule) -> rule.withWeight(rule.weight() + 1));
		assertEquals(Optional.empty(), BiomeProfile.matching(rules));
	}
}

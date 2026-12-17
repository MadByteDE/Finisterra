package de.madbyte.finisterra.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import de.madbyte.finisterra.Finisterra;

/**
 * Settings written as in {@code settings.json} laid over others: by a profile, and by a config file that starts from one.
 * They are corrected like the file, and biome rules merge field by field.
 */
final class SettingsOverlay {
	private SettingsOverlay() {
	}

	/** @param source names the file or profile in the log */
	static FiniteWorldSettings over(FiniteWorldSettings base, JsonObject changes, String source) {
		JsonObject corrected = changes.deepCopy();
		ConfigCorrections.apply(corrected).forEach(message -> Finisterra.LOGGER.warn("{}: {}", source, message));
		corrected.remove(FiniteWorldSettings.WORLDGEN_VERSION);
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, base).getOrThrow().getAsJsonObject();
		if (base.biomeCellChunks() == FiniteWorldSettings.automaticBiomeCellChunks(base.islandChunks())) {
			// An automatic cell size follows the island size the changes may set.
			json.remove(FiniteWorldSettings.BIOME_CELL_SIZE);
		}
		corrected.entrySet().forEach(change -> {
			if (change.getKey().equals(FiniteWorldSettings.BIOMES) && change.getValue() instanceof JsonObject rules) {
				JsonObject baseRules = json.getAsJsonObject(FiniteWorldSettings.BIOMES);
				rules.entrySet().forEach(rule -> baseRules.add(rule.getKey(), mergedRule(baseRules.get(rule.getKey()), rule.getValue())));
			} else {
				json.add(change.getKey(), change.getValue());
			}
		});
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, json)
				.resultOrPartial(error -> Finisterra.LOGGER.warn("{}: {}", source, error))
				.orElse(base);
	}

	/** The base rule with the changed fields over it. */
	private static JsonElement mergedRule(JsonElement base, JsonElement change) {
		if (!(base instanceof JsonObject baseRule) || !(change instanceof JsonObject changedFields)) {
			return change;
		}
		JsonObject merged = baseRule.deepCopy();
		changedFields.entrySet().forEach(field -> merged.add(field.getKey(), field.getValue()));
		return merged;
	}
}

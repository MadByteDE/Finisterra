package de.madbyte.finisterra.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.resources.Identifier;

/**
 * Repairs a hand-written config before it is read: numbers outside their range are clamped, and values that still cannot
 * be read take their default one by one, instead of the whole file. Each change is reported.
 */
final class ConfigCorrections {
	private static final String BIOMES = "biomes";
	private static final String WEIGHT = "weight";
	private static final List<NumberField> NUMBERS = List.of(
			new NumberField("island_size_chunks", FiniteWorldSettings.MIN_ISLAND_CHUNKS, FiniteWorldSettings.MAX_ISLAND_CHUNKS),
			new NumberField("ocean_margin_chunks", FiniteWorldSettings.MIN_OCEAN_MARGIN_CHUNKS, FiniteWorldSettings.MAX_OCEAN_MARGIN_CHUNKS),
			new NumberField("island_roundness", 0, FiniteWorldSettings.MAX_ISLAND_ROUNDNESS),
			new NumberField("outline_deformation", 0, FiniteWorldSettings.MAX_OUTLINE_DEFORMATION),
			new NumberField("headland_reach", 0, FiniteWorldSettings.MAX_HEADLAND_REACH),
			new NumberField("biome_cell_size_chunks", FiniteWorldSettings.MIN_BIOME_CELL_CHUNKS, FiniteWorldSettings.MAX_BIOME_CELL_CHUNKS));

	private record NumberField(String name, int min, int max) {
	}

	private ConfigCorrections() {
	}

	/** Corrects the file's content in place; unknown names stay, the codec ignores them. */
	static List<String> apply(JsonObject json) {
		List<String> messages = new ArrayList<>();
		NUMBERS.forEach(field -> clamp(json, field.name(), field.name(), field.min(), field.max(), messages));
		Set<String> known = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, FiniteWorldSettings.DEFAULT).getOrThrow()
				.getAsJsonObject().keySet();
		for (String name : List.copyOf(json.keySet())) {
			if (!known.contains(name)) {
				messages.add(name + ": unknown setting, ignored");
			} else if (name.equals(BIOMES) && json.get(name) instanceof JsonObject rules) {
				correctRules(rules, messages);
			} else if (!readable(name, json.get(name))) {
				json.remove(name);
				messages.add(name + ": invalid value, using the default");
			}
		}
		return messages;
	}

	private static void correctRules(JsonObject rules, List<String> messages) {
		for (String biome : List.copyOf(rules.keySet())) {
			String label = BIOMES + "." + biome;
			if (rules.get(biome) instanceof JsonObject rule) {
				clamp(rule, WEIGHT, label + "." + WEIGHT, BiomeRule.MIN_WEIGHT, BiomeRule.MAX_WEIGHT, messages);
			}
			if (Identifier.read(biome).isError() || BiomeRule.CODEC.parse(JsonOps.INSTANCE, rules.get(biome)).isError()) {
				rules.remove(biome);
				messages.add(label + ": invalid rule, using the default");
			}
		}
	}

	private static boolean readable(String name, JsonElement value) {
		JsonObject single = new JsonObject();
		single.add(name, value);
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, single).isSuccess();
	}

	private static void clamp(JsonObject json, String name, String label, int min, int max, List<String> messages) {
		JsonElement value = json.get(name);
		if (value == null) {
			return;
		}
		if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			json.remove(name);
			messages.add(label + ": invalid value, using the default");
			return;
		}
		int number = value.getAsInt();
		int clamped = Math.clamp(number, min, max);
		if (clamped != number) {
			json.addProperty(name, clamped);
			messages.add(label + ": " + number + " is outside " + min + "–" + max + ", using " + clamped);
		}
	}
}

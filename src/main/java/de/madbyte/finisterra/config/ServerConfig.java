package de.madbyte.finisterra.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.platform.Platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * {@code config/finisterra.json}: the settings of worlds that a dedicated server creates. Read only when a new world is
 * created; existing worlds keep the settings stored with them.
 */
public final class ServerConfig {
	/** Left out of a written file, so that the cell size follows the island size until an admin sets it. */
	private static final String CELL_SIZE = "biome_cell_size_chunks";
	private static final String BIOMES = "biomes";
	/** What {@link #load} corrected in the file, for {@code /finisterra info}. */
	private static volatile List<String> corrections = List.of();

	private ServerConfig() {
	}

	private static Path path() {
		return Platform.INSTANCE.configDir().resolve(Finisterra.MOD_ID + ".json");
	}

	/** Reads the file, or first writes the defaults with a rule for every biome, so that admins see all they can change. */
	public static FiniteWorldSettings load(Collection<String> biomes) {
		Path path = path();
		if (Files.notExists(path)) {
			FiniteWorldSettings defaults = FiniteWorldSettings.DEFAULT.withExplicitRules(biomes);
			write(path, defaults);
			return defaults;
		}
		try {
			JsonElement json = JsonParser.parseString(Files.readString(path));
			if (json.isJsonObject()) {
				corrections = List.copyOf(ConfigCorrections.apply(json.getAsJsonObject()));
				corrections.forEach(message -> Finisterra.LOGGER.warn("{}: {}", path.getFileName(), message));
			}
			return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(IllegalStateException::new);
		} catch (IOException | RuntimeException e) {
			Finisterra.LOGGER.error("Could not read {}, using the default settings", path, e);
			return FiniteWorldSettings.DEFAULT;
		}
	}

	public static List<String> corrections() {
		return corrections;
	}

	private static void write(Path path, FiniteWorldSettings settings) {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, settings).getOrThrow().getAsJsonObject();
		json.remove(CELL_SIZE);
		JsonObject sortedRules = new JsonObject();
		json.getAsJsonObject(BIOMES).entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(rule -> sortedRules.add(rule.getKey(), rule.getValue()));
		json.add(BIOMES, sortedRules);
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(json));
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not write {}", path, e);
		}
	}
}

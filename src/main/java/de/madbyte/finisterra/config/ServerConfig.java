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
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * {@code config/finisterra.json}: the settings of worlds that a dedicated server creates. Read only when a new world is
 * created; existing worlds keep the settings stored with them.
 */
public final class ServerConfig {
	/** Left out of a written file with an automatic cell size, so that it follows the island size until an admin sets it. */
	private static final String CELL_SIZE = "biome_cell_size_chunks";
	private static final String BIOMES = "biomes";
	/** Set when {@link #load} wrote the defaults, until {@link #completeBiomeRules} adds the biomes known only later. */
	private static volatile boolean writtenThisRun;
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
			writtenThisRun = true;
			return defaults;
		}
		try {
			JsonElement json = JsonParser.parseString(Files.readString(path));
			if (json.isJsonObject()) {
				corrections = List.copyOf(ConfigCorrections.apply(json.getAsJsonObject()));
				corrections.forEach(message -> Finisterra.LOGGER.warn("{}: {}", path.getFileName(), message));
				addMissingDefaults(json.getAsJsonObject());
			}
			return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(IllegalStateException::new);
		} catch (IOException | RuntimeException e) {
			Finisterra.LOGGER.error("Could not read {}, using the default settings", path, e);
			return FiniteWorldSettings.DEFAULT;
		}
	}

	/**
	 * The codec reads fields added after 1.0.0 as off, for existing worlds; the file is only for new ones, which always get the
	 * current worldgen, also from a file written before an update.
	 */
	static void addMissingDefaults(JsonObject json) {
		json.addProperty(FiniteWorldSettings.WORLDGEN_VERSION, FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
		if (!json.has("rock_formations")) {
			json.addProperty("rock_formations", SettingsCodecs.serializedName(FiniteWorldSettings.DEFAULT.rockFormations()));
		}
		if (!json.has("coastal_cliffs")) {
			json.addProperty("coastal_cliffs", SettingsCodecs.serializedName(FiniteWorldSettings.DEFAULT.coastalCliffs()));
		}
	}

	/**
	 * Saves settings from the world creation screen as the file, for a dedicated server or later worlds; an existing file
	 * is kept as {@code finisterra.json.bak}.
	 *
	 * @param automaticCellSize whether to leave out the cell size, so that it follows the island size
	 * @return whether the file was written
	 */
	public static boolean export(FiniteWorldSettings settings, boolean automaticCellSize) {
		Path path = path();
		try {
			if (Files.exists(path)) {
				Files.copy(path, path.resolveSibling(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
			}
			writeFile(path, settings, automaticCellSize);
			return true;
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not write {}", path, e);
			return false;
		}
	}

	/**
	 * Rewrites a file that {@link #load} created in this run with the biomes of the started world: TerraBlender loads its data
	 * driven regions only when the server starts, after the file was written.
	 */
	public static void completeBiomeRules(Collection<String> biomes) {
		if (writtenThisRun) {
			writtenThisRun = false;
			write(path(), FiniteWorldSettings.DEFAULT.withExplicitRules(biomes));
		}
	}

	public static List<String> corrections() {
		return corrections;
	}

	private static void write(Path path, FiniteWorldSettings settings) {
		try {
			writeFile(path, settings, true);
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not write {}", path, e);
		}
	}

	private static void writeFile(Path path, FiniteWorldSettings settings, boolean automaticCellSize) throws IOException {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, settings).getOrThrow().getAsJsonObject();
		if (automaticCellSize) {
			json.remove(CELL_SIZE);
		}
		json.remove(FiniteWorldSettings.WORLDGEN_VERSION);
		JsonObject sortedRules = new JsonObject();
		json.getAsJsonObject(BIOMES).entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(rule -> sortedRules.add(rule.getKey(), rule.getValue()));
		json.add(BIOMES, sortedRules);
		Files.createDirectories(path.getParent());
		Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(json));
	}
}

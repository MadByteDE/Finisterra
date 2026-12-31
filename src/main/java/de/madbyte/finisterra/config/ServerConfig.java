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
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** {@code config/finisterra/settings.json}: the settings of new worlds. Existing worlds keep those stored with them. */
public final class ServerConfig {
	private static final String BIOMES = FiniteWorldSettings.BIOMES;
	/** A profile the file starts from; its other fields go over it. */
	private static final String PROFILE = "profile";
	private static final List<String> EXAMPLE_BIOMES = List.of("minecraft:plains");
	/** Set when {@link #load} wrote the defaults, until {@link #completeBiomeRules} adds the biomes known only later. */
	private static volatile boolean writtenThisRun;
	private static volatile List<String> corrections = List.of();

	private ServerConfig() {
	}

	static Path folder() {
		return Platform.INSTANCE.configDir().resolve(Finisterra.MOD_ID);
	}

	/** Moves the files from before 1.3.0 into the folder once. */
	private static Path path() {
		Path path = folder().resolve("settings.json");
		Path old = Platform.INSTANCE.configDir().resolve(Finisterra.MOD_ID + ".json");
		moveOnce(old.resolveSibling(old.getFileName() + ".bak"), path.resolveSibling(path.getFileName() + ".bak"));
		return moveOnce(old, path) ? path : old;
	}

	/** @return false if the old file is still there */
	private static boolean moveOnce(Path old, Path path) {
		if (Files.notExists(old) || Files.exists(path)) {
			return true;
		}
		try {
			Files.createDirectories(path.getParent());
			Files.move(old, path);
			Finisterra.LOGGER.info("Moved {} to {}", old, path);
			return true;
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not move {} to {}", old, path, e);
			return false;
		}
	}

	/** Written for reference, never read. */
	private static Path referencePath() {
		return folder().resolve("defaults.json");
	}

	/**
	 * Without a file, writes the defaults with a rule for every biome, so that admins see all they can change.
	 *
	 * @param biomes      biomes that get a rule in a new file
	 * @param profileById a profile applied to the defaults
	 */
	public static FiniteWorldSettings load(Collection<String> biomes, Function<String, Optional<FiniteWorldSettings>> profileById) {
		Path path = path();
		if (Files.notExists(path)) {
			FiniteWorldSettings defaults = FiniteWorldSettings.DEFAULT.withExplicitRules(biomes);
			write(path, defaults);
			writtenThisRun = true;
			return defaults;
		}
		return read(path, true, profileById).orElse(FiniteWorldSettings.DEFAULT);
	}

	public static boolean exists() {
		return Files.exists(path());
	}

	/** For singleplayer; never writes a file. */
	public static Optional<FiniteWorldSettings> loadIfPresent(Function<String, Optional<FiniteWorldSettings>> profileById) {
		Path path = path();
		return Files.exists(path) ? read(path, false, profileById) : Optional.empty();
	}

	/** Corrections are reported in {@code /finisterra info} only for the world of a dedicated server. */
	private static Optional<FiniteWorldSettings> read(Path path, boolean reportCorrections,
			Function<String, Optional<FiniteWorldSettings>> profileById) {
		try {
			JsonElement json = JsonParser.parseString(Files.readString(path));
			if (!(json instanceof JsonObject object)) {
				throw new IllegalStateException("Not an object: " + json);
			}
			return Optional.of(parse(object, path.getFileName().toString(), reportCorrections, profileById));
		} catch (IOException | RuntimeException e) {
			Finisterra.LOGGER.error("Could not read {}, using the default settings", path, e);
			return Optional.empty();
		}
	}

	/** For the dev preview export. */
	public static FiniteWorldSettings parse(JsonObject object, String name, Function<String, Optional<FiniteWorldSettings>> profileById) {
		return parse(object.deepCopy(), name, false, profileById);
	}

	private static FiniteWorldSettings parse(JsonObject object, String fileName, boolean reportCorrections,
			Function<String, Optional<FiniteWorldSettings>> profileById) {
		JsonElement profileId = object.remove(PROFILE);
		List<String> found = new ArrayList<>(ConfigCorrections.apply(object));
		Optional<FiniteWorldSettings> profile = Optional.ofNullable(profileId).flatMap(id -> startingProfile(id, profileById, found));
		found.forEach(message -> Finisterra.LOGGER.warn("{}: {}", fileName, message));
		if (reportCorrections) {
			corrections = List.copyOf(found);
		}
		if (profile.isPresent()) {
			return SettingsOverlay.over(profile.get(), withoutDefaultRules(object), fileName);
		}
		addMissingDefaults(object);
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, object).getOrThrow(IllegalStateException::new);
	}

	private static Optional<FiniteWorldSettings> startingProfile(JsonElement id, Function<String, Optional<FiniteWorldSettings>> profileById,
			List<String> found) {
		Optional<FiniteWorldSettings> profile = id.isJsonPrimitive() ? profileById.apply(id.getAsString()) : Optional.empty();
		if (profile.isEmpty()) {
			found.add(PROFILE + ": unknown profile " + id + ", ignored");
		}
		return profile;
	}

	/** Under a profile, rules that equal the defaults (as a written file lists for every biome) leave its biome choice alone. */
	private static JsonObject withoutDefaultRules(JsonObject json) {
		if (json.get(BIOMES) instanceof JsonObject rules) {
			List.copyOf(rules.keySet()).stream()
					.filter(biome -> BiomeRule.CODEC.parse(JsonOps.INSTANCE, rules.get(biome)).result()
							.filter(rule -> rule.equals(DefaultBiomeRules.ruleFor(biome))).isPresent())
					.forEach(rules::remove);
		}
		return json;
	}

	/** The codec reads missing fields as in old worlds; the file is only for new ones, which get the current defaults and worldgen. */
	public static void addMissingDefaults(JsonObject json) {
		json.addProperty(FiniteWorldSettings.WORLDGEN_VERSION, FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
		if (!json.has(FiniteWorldSettings.ROCK_FORMATIONS)) {
			json.addProperty(FiniteWorldSettings.ROCK_FORMATIONS, SettingsCodecs.serializedName(FiniteWorldSettings.DEFAULT.rockFormations()));
		}
		if (!json.has(FiniteWorldSettings.OUTLINE_DEFORMATION)) {
			json.addProperty(FiniteWorldSettings.OUTLINE_DEFORMATION, FiniteWorldSettings.DEFAULT.outlineDeformation());
		}
	}

	/**
	 * Writes only what differs from the defaults, so that later changes to them still reach new worlds.
	 *
	 * @param settings          the values to write
	 * @param automaticCellSize whether the cell size follows the island size and is left out
	 * @return false if the file could not be written
	 */
	public static boolean export(FiniteWorldSettings settings, boolean automaticCellSize) {
		return writeKeepingOld(path(), changes(settings, FiniteWorldSettings.DEFAULT, automaticCellSize));
	}

	/** Only the fields and biome rules that differ from the base; an automatic cell size is left out. */
	static JsonObject changes(FiniteWorldSettings settings, FiniteWorldSettings base, boolean automaticCellSize) {
		JsonObject json = toJson(settings, automaticCellSize);
		JsonObject baseJson = toJson(base.withExplicitRules(settings.biomeRules().keySet()), false);
		JsonObject rules = json.getAsJsonObject(BIOMES);
		removeEqual(rules, baseJson.getAsJsonObject(BIOMES));
		if (rules.isEmpty()) {
			json.remove(BIOMES);
		}
		removeEqual(json, baseJson);
		return json;
	}

	static void removeEqual(JsonObject json, JsonObject base) {
		base.keySet().stream().filter(key -> base.get(key).equals(json.get(key))).forEach(json::remove);
	}

	static boolean writeKeepingOld(Path path, JsonObject json) {
		try {
			if (Files.exists(path)) {
				Files.copy(path, path.resolveSibling(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
			}
			writeFile(path, json);
			return true;
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not write {}", path, e);
			return false;
		}
	}

	/** Rewrites a file created in this run, as TerraBlender loads its data driven regions only after it was written. */
	public static void completeBiomeRules(Collection<String> biomes) {
		write(referencePath(), FiniteWorldSettings.DEFAULT.withExplicitRules(EXAMPLE_BIOMES));
		try {
			Files.deleteIfExists(Platform.INSTANCE.configDir().resolve(Finisterra.MOD_ID + "-defaults.json"));
		} catch (IOException e) {
			Finisterra.LOGGER.warn("Could not delete the old reference file", e);
		}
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
			writeFile(path, toJson(settings, true));
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not write {}", path, e);
		}
	}

	private static void writeFile(Path path, JsonObject json) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(json));
	}

	private static JsonObject toJson(FiniteWorldSettings settings, boolean automaticCellSize) {
		JsonObject json = settings.toJson();
		if (automaticCellSize) {
			json.remove(FiniteWorldSettings.BIOME_CELL_SIZE);
		}
		json.remove(FiniteWorldSettings.WORLDGEN_VERSION);
		JsonObject sortedRules = new JsonObject();
		json.getAsJsonObject(BIOMES).entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(rule -> sortedRules.add(rule.getKey(), rule.getValue()));
		json.add(BIOMES, sortedRules);
		return json;
	}
}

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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * {@code config/finisterra/settings.json}: the settings of new worlds, those a dedicated server creates and the starting values of the
 * world creation screen. Read only when a new world is created; existing worlds keep the settings stored with them.
 */
public final class ServerConfig {
	/** Left out of a written file with an automatic cell size, so that it follows the island size until an admin sets it. */
	static final String CELL_SIZE = "biome_cell_size_chunks";
	static final String BIOMES = "biomes";
	/** A profile the file starts from; its other fields go over it. */
	private static final String PROFILE = "profile";
	private static final List<String> EXAMPLE_BIOMES = List.of("minecraft:plains");
	/** Set when {@link #load} wrote the defaults, until {@link #completeBiomeRules} adds the biomes known only later. */
	private static volatile boolean writtenThisRun;
	/** What {@link #load} corrected in the file, for {@code /finisterra info}. */
	private static volatile List<String> corrections = List.of();

	private ServerConfig() {
	}

	/** {@code config/finisterra/}, which also holds the player's own profiles. */
	static Path folder() {
		return Platform.INSTANCE.configDir().resolve(Finisterra.MOD_ID);
	}

	/** Moves the files from before 1.3.0, {@code config/finisterra.json} and its backup, into the folder once. */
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

	/** A reference with every setting at its default and one biome rule as an example; written, never read. */
	private static Path referencePath() {
		return folder().resolve("defaults.json");
	}

	/**
	 * Reads the file, or first writes the defaults with a rule for every biome, so that admins see all they can change.
	 *
	 * @param profileById a profile applied to the defaults, for the field {@code profile}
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

	/** The settings a new singleplayer world starts with, if there is a file; never writes one. */
	public static Optional<FiniteWorldSettings> loadIfPresent(Function<String, Optional<FiniteWorldSettings>> profileById) {
		Path path = path();
		return Files.exists(path) ? read(path, false, profileById) : Optional.empty();
	}

	/** @param reportCorrections whether {@code /finisterra info} shows what was corrected (only for the world of a dedicated server) */
	private static Optional<FiniteWorldSettings> read(Path path, boolean reportCorrections,
			Function<String, Optional<FiniteWorldSettings>> profileById) {
		try {
			JsonElement json = JsonParser.parseString(Files.readString(path));
			if (!(json instanceof JsonObject object)) {
				throw new IllegalStateException("Not an object: " + json);
			}
			String fileName = path.getFileName().toString();
			JsonElement profileId = object.remove(PROFILE);
			List<String> found = new ArrayList<>(ConfigCorrections.apply(object));
			Optional<FiniteWorldSettings> profile = Optional.ofNullable(profileId).flatMap(id -> startingProfile(id, profileById, found));
			found.forEach(message -> Finisterra.LOGGER.warn("{}: {}", fileName, message));
			if (reportCorrections) {
				corrections = List.copyOf(found);
			}
			if (profile.isPresent()) {
				return Optional.of(SettingsOverlay.over(profile.get(), withoutDefaultRules(object), fileName));
			}
			addMissingDefaults(object);
			return Optional.of(FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, object).getOrThrow(IllegalStateException::new));
		} catch (IOException | RuntimeException e) {
			Finisterra.LOGGER.error("Could not read {}, using the default settings", path, e);
			return Optional.empty();
		}
	}

	/** The profile the file starts from; one that does not exist is added to the corrections found. */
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

	/**
	 * The codec reads fields added after 1.0.0 as off and old defaults as they were, for existing worlds; the file is only for new ones, which always get the
	 * current worldgen, also from a file written before an update.
	 */
	static void addMissingDefaults(JsonObject json) {
		json.addProperty(FiniteWorldSettings.WORLDGEN_VERSION, FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
		if (!json.has("rock_formations")) {
			json.addProperty("rock_formations", SettingsCodecs.serializedName(FiniteWorldSettings.DEFAULT.rockFormations()));
		}
		if (!json.has("outline_deformation")) {
			json.addProperty("outline_deformation", FiniteWorldSettings.DEFAULT.outlineDeformation());
		}
	}

	/**
	 * Saves settings from the world creation screen as the file, for later worlds and a dedicated server; an existing file
	 * is kept as {@code settings.json.bak}. Only what differs from the defaults is written, so that later changes to them
	 * still reach new worlds.
	 *
	 * @param automaticCellSize whether to leave out the cell size, so that it follows the island size
	 * @return whether the file was written
	 */
	public static boolean export(FiniteWorldSettings settings, boolean automaticCellSize) {
		JsonObject json = toJson(settings, automaticCellSize);
		keepChangesOnly(json, settings, FiniteWorldSettings.DEFAULT);
		return writeKeepingOld(path(), json);
	}

	/**
	 * Saves settings as the player's own profile, {@code config/finisterra/profiles/<file name>.json}, with only what differs
	 * from the starting values the profile will be applied to.
	 *
	 * @return the profile as written, empty if it could not be
	 */
	public static Optional<Profiles.Entry> exportProfile(String name, FiniteWorldSettings settings, FiniteWorldSettings start,
			boolean automaticCellSize) {
		String fileName = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
		if (fileName.isEmpty()) {
			return Optional.empty();
		}
		JsonObject changes = toJson(settings, automaticCellSize);
		keepChangesOnly(changes, settings, start);
		JsonObject profile = new JsonObject();
		profile.addProperty("name", name.strip());
		profile.add("settings", changes);
		Path path = Profiles.configFolder().resolve(fileName + ".json");
		return writeKeepingOld(path, profile) ? Profiles.read(path) : Optional.empty();
	}

	/** An existing file is kept with the suffix {@code .bak}. */
	private static boolean writeKeepingOld(Path path, JsonObject json) {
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

	/**
	 * Writes the reference file and rewrites a file that {@link #load} created in this run with the biomes of the started world:
	 * TerraBlender loads its data driven regions only when the server starts, after the file was written.
	 */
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

	/** Removes the biome rules and fields that equal those of the base; {@link #addMissingDefaults} restores those read as off. */
	private static void keepChangesOnly(JsonObject json, FiniteWorldSettings settings, FiniteWorldSettings base) {
		JsonObject rules = json.getAsJsonObject(BIOMES);
		settings.biomeRules().forEach((biome, rule) -> {
			if (rule.equals(base.ruleFor(biome))) {
				rules.remove(biome);
			}
		});
		if (rules.isEmpty()) {
			json.remove(BIOMES);
		}
		JsonObject baseJson = toJson(base, false);
		baseJson.keySet().stream().filter(key -> baseJson.get(key).equals(json.get(key))).toList().forEach(json::remove);
	}

	private static void writeFile(Path path, JsonObject json) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(json));
	}

	private static JsonObject toJson(FiniteWorldSettings settings, boolean automaticCellSize) {
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, settings).getOrThrow().getAsJsonObject();
		if (automaticCellSize) {
			json.remove(CELL_SIZE);
		}
		json.remove(FiniteWorldSettings.WORLDGEN_VERSION);
		JsonObject sortedRules = new JsonObject();
		json.getAsJsonObject(BIOMES).entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(rule -> sortedRules.add(rule.getKey(), rule.getValue()));
		json.add(BIOMES, sortedRules);
		return json;
	}
}

package de.madbyte.finisterra.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import de.madbyte.finisterra.Finisterra;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** From a data pack registry that is never synced, so vanilla clients can join, and the player's own from the config folder. */
public final class Profiles {
	public static final ResourceKey<Registry<Profile>> REGISTRY = ResourceKey.createRegistryKey(Finisterra.id("profile"));
	/** Namespace of the profiles in the config folder. */
	public static final String CUSTOM = "custom";
	public static final String STANDARD = Finisterra.MOD_ID + ":standard";
	/** Ours first in this order (all climates, single climates, for fun), then those of data packs by id, then the player's own. */
	private static final List<String> OURS = List.of("standard", "no_snow", "temperate", "tropical", "frost", "wasteland", "castaway",
			"colourful");

	private Profiles() {
	}

	public record Entry(String id, Profile profile) {
		public Component name() {
			return text(profile.name()).orElseGet(() -> Component.literal(id));
		}

		public Optional<Component> description() {
			return text(profile.description());
		}

		private static Optional<Component> text(Optional<JsonElement> json) {
			return json.flatMap(value -> ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, value).result());
		}
	}

	public static List<Entry> all(HolderLookup.Provider registries) {
		List<Entry> entries = new ArrayList<>();
		registries.lookup(REGISTRY).ifPresent(lookup -> lookup.listElements()
				.forEach(holder -> entries.add(new Entry(holder.key().identifier().toString(), holder.value()))));
		entries.addAll(fromConfigFolder());
		entries.sort(Comparator.comparingInt(Profiles::rank).thenComparing(Entry::id));
		return List.copyOf(entries);
	}

	/**
	 * Finds a profile by id and applies it to the defaults, for the config file.
	 *
	 * @param registries  holds the profiles and biome tags
	 * @param biomes      read only for a profile, as this collects the biome regions
	 * @param modClimates likewise
	 */
	public static Function<String, Optional<FiniteWorldSettings>> resolver(HolderLookup.Provider registries, Supplier<Collection<String>> biomes,
			Supplier<Map<String, ModBiomeClimate>> modClimates) {
		return id -> find(all(registries), id).map(entry -> entry.profile()
				.apply(FiniteWorldSettings.DEFAULT, installed(registries, biomes.get(), modClimates.get()), entry.id()));
	}

	public static InstalledBiomes installed(HolderLookup.Provider registries, Collection<String> biomes, Map<String, ModBiomeClimate> modClimates) {
		return new InstalledBiomes(biomes, modClimates, biomeTags(registries));
	}

	/**
	 * Keeps the changes made by hand when switching to another profile, field by field also in the biome rules.
	 *
	 * @param start             the values to lay the changes over
	 * @param current           the values with the changes
	 * @param before            the values the changes were made over
	 * @param automaticCellSize whether the cell size follows the island size
	 */
	public static FiniteWorldSettings withChanges(FiniteWorldSettings start, FiniteWorldSettings current, FiniteWorldSettings before,
			boolean automaticCellSize) {
		JsonObject changes = ServerConfig.changes(current, before, automaticCellSize);
		JsonObject beforeRules = before.toJson().getAsJsonObject(FiniteWorldSettings.BIOMES);
		if (changes.get(FiniteWorldSettings.BIOMES) instanceof JsonObject rules) {
			rules.entrySet().forEach(rule -> {
				if (rule.getValue() instanceof JsonObject fields && beforeRules.get(rule.getKey()) instanceof JsonObject old) {
					ServerConfig.removeEqual(fields, old);
				}
			});
		}
		return SettingsOverlay.over(start, changes, "changes by hand");
	}

	public static Optional<Entry> find(List<Entry> entries, String id) {
		return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
	}

	private static Function<String, Collection<String>> biomeTags(HolderLookup.Provider registries) {
		HolderLookup.RegistryLookup<Biome> biomes = registries.lookupOrThrow(Registries.BIOME);
		return tag -> Optional.ofNullable(Identifier.tryParse(tag))
				.flatMap(id -> biomes.get(TagKey.create(Registries.BIOME, id)))
				.map(set -> set.stream().flatMap(holder -> holder.unwrapKey().stream()).map(key -> key.identifier().toString()).toList())
				.orElse(List.of());
	}

	static Path configFolder() {
		return ServerConfig.folder().resolve("profiles");
	}

	private static List<Entry> fromConfigFolder() {
		Path folder = configFolder();
		if (!Files.isDirectory(folder)) {
			return List.of();
		}
		try (Stream<Path> files = Files.list(folder)) {
			return files.filter(file -> file.getFileName().toString().endsWith(".json")).sorted().flatMap(file -> read(file).stream()).toList();
		} catch (IOException e) {
			Finisterra.LOGGER.error("Could not list {}", folder, e);
			return List.of();
		}
	}

	/**
	 * Saves a profile of the player's own with only what differs from the starting values.
	 *
	 * @param name              shown in the list, also gives the file name
	 * @param settings          the values to save
	 * @param start             the values the profile will be applied to
	 * @param automaticCellSize whether the cell size follows the island size
	 * @return the profile as written, empty if that failed
	 */
	public static Optional<Entry> save(String name, FiniteWorldSettings settings, FiniteWorldSettings start, boolean automaticCellSize) {
		String fileName = fileName(name);
		if (fileName.isEmpty()) {
			return Optional.empty();
		}
		JsonObject profile = new JsonObject();
		profile.addProperty("name", name.strip());
		profile.add("settings", ServerConfig.changes(settings, start, automaticCellSize));
		Path path = configFolder().resolve(fileName + ".json");
		return ServerConfig.writeKeepingOld(path, profile) ? read(path) : Optional.empty();
	}

	/** Only lower-case letters, digits and underscores, so that a name never leads out of the folder. */
	private static String fileName(String name) {
		return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
	}

	private static Optional<Entry> read(Path file) {
		String name = file.getFileName().toString();
		String id = CUSTOM + ":" + name.substring(0, name.length() - ".json".length());
		try {
			return Profile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
					.resultOrPartial(error -> Finisterra.LOGGER.warn("{}: {}", file, error))
					.map(profile -> new Entry(id, profile));
		} catch (IOException | RuntimeException e) {
			Finisterra.LOGGER.error("Could not read {}", file, e);
			return Optional.empty();
		}
	}

	private static int rank(Entry entry) {
		int ours = OURS.indexOf(entry.id().substring(entry.id().indexOf(':') + 1));
		if (entry.id().startsWith(Finisterra.MOD_ID + ":") && ours >= 0) {
			return ours;
		}
		return entry.id().startsWith(CUSTOM + ":") ? OURS.size() + 1 : OURS.size();
	}
}

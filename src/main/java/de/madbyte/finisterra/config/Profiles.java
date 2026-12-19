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

/**
 * Where profiles come from: a data pack registry that is never synced (ours ship in the jar the same way), and the player's
 * own in {@code config/finisterra/profiles/}.
 */
public final class Profiles {
	public static final ResourceKey<Registry<Profile>> REGISTRY = ResourceKey.createRegistryKey(Finisterra.id("profile"));
	/** Namespace of the profiles in the config folder. */
	public static final String CUSTOM = "custom";
	public static final String STANDARD = Finisterra.MOD_ID + ":standard";
	/** Ours first in this order, then those of data packs by id, then the player's own. */
	private static final List<String> OURS = List.of("standard", "no_snow", "temperate", "tropical", "frost", "wasteland", "castaway");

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
	 * A profile by id applied to the defaults, for the config file's field {@code profile}.
	 *
	 * @param biomes      read only for a profile, as they collect the biome regions
	 * @param modClimates likewise
	 */
	public static Function<String, Optional<FiniteWorldSettings>> resolver(HolderLookup.Provider registries, Supplier<Collection<String>> biomes,
			Supplier<Map<String, ModBiomeClimate>> modClimates) {
		return id -> find(all(registries), id).map(entry -> entry.profile()
				.apply(FiniteWorldSettings.DEFAULT, installed(registries, biomes.get(), modClimates.get()), entry.id()));
	}

	/** The biomes profiles are applied to, with the biome tags of the registries. */
	public static InstalledBiomes installed(HolderLookup.Provider registries, Collection<String> biomes, Map<String, ModBiomeClimate> modClimates) {
		return new InstalledBiomes(biomes, modClimates, biomeTags(registries));
	}

	/**
	 * The starting values with the changes made by hand over a profile's values laid over them, field by field also in the
	 * biome rules: switching to another profile keeps what that profile does not set itself.
	 *
	 * @param before the values the changes were made over: the profile applied to the starting values, or these
	 */
	public static FiniteWorldSettings withChanges(FiniteWorldSettings start, FiniteWorldSettings current, FiniteWorldSettings before,
			boolean automaticCellSize) {
		JsonObject changes = ServerConfig.changes(current, before, automaticCellSize);
		JsonObject beforeRules = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, before).getOrThrow().getAsJsonObject()
				.getAsJsonObject(FiniteWorldSettings.BIOMES);
		if (changes.get(FiniteWorldSettings.BIOMES) instanceof JsonObject rules) {
			rules.entrySet().forEach(rule -> {
				if (rule.getValue() instanceof JsonObject fields && beforeRules.get(rule.getKey()) instanceof JsonObject old) {
					old.keySet().stream().filter(field -> old.get(field).equals(fields.get(field))).toList().forEach(fields::remove);
				}
			});
		}
		return SettingsOverlay.over(start, changes, "changes by hand");
	}

	public static Optional<Entry> find(List<Entry> entries, String id) {
		return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
	}

	/** The members of a biome tag, by its id without {@code #}; empty for unknown tags. */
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
	 * Saves settings as the player's own profile, {@code config/finisterra/profiles/<file name>.json}, with only what differs
	 * from the starting values the profile will be applied to.
	 *
	 * @return the profile as written, empty if it could not be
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

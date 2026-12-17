package de.madbyte.finisterra.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;

import net.minecraft.util.ExtraCodecs;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A preset for the settings of new worlds, from a data pack ({@code data/<namespace>/finisterra/profile/}) or the config
 * folder. It is applied to the starting values: first the biome choice, then its settings, which read like
 * {@code settings.json}. Every field is optional and read leniently, so a broken profile never stops a world from loading.
 *
 * @param name          text component as JSON, read only for display
 * @param description   likewise
 * @param climates      the climates whose biomes stay on, see {@link ProfileClimate}; empty for all
 * @param enableBiomes  biomes and biome tags ({@code #c:is_desert}) switched on
 * @param disableBiomes biomes and biome tags switched off, over the others
 * @param settings      settings as in the config file; biome rules merge with the starting ones field by field
 */
public record Profile(Optional<JsonElement> name, Optional<JsonElement> description, Optional<List<String>> climates, List<String> enableBiomes,
		List<String> disableBiomes, JsonElement settings) {
	private static final String BIOMES = "biomes";
	private static final String CELL_SIZE = "biome_cell_size_chunks";

	public static final Codec<Profile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ExtraCodecs.JSON.lenientOptionalFieldOf("name").forGetter(Profile::name),
			ExtraCodecs.JSON.lenientOptionalFieldOf("description").forGetter(Profile::description),
			logged("climates", Codec.STRING.listOf()).lenientOptionalFieldOf("climates").forGetter(Profile::climates),
			logged("enable_biomes", Codec.STRING.listOf()).lenientOptionalFieldOf("enable_biomes", List.of()).forGetter(Profile::enableBiomes),
			logged("disable_biomes", Codec.STRING.listOf()).lenientOptionalFieldOf("disable_biomes", List.of()).forGetter(Profile::disableBiomes),
			ExtraCodecs.JSON.lenientOptionalFieldOf("settings", new JsonObject()).forGetter(Profile::settings)
	).apply(instance, Profile::new));

	/**
	 * @param source     names the profile in the log
	 * @param tagMembers the biomes of a biome tag, by its id without {@code #}
	 */
	public FiniteWorldSettings apply(FiniteWorldSettings start, Collection<String> biomes, Map<String, ModBiomeClimate> modClimates,
			Function<String, Collection<String>> tagMembers, String source) {
		Optional<Set<ProfileClimate>> kept = climates.map(names -> climatesOf(names, source));
		Set<String> enabled = expand(enableBiomes, biomes, tagMembers, source);
		Set<String> disabled = expand(disableBiomes, biomes, tagMembers, source);
		Map<String, BiomeRule> rules = new LinkedHashMap<>(start.biomeRules());
		for (String biome : biomes) {
			BiomeRule rule = start.ruleFor(biome);
			boolean inClimate = kept.map(set -> ProfileClimate.isNeutral(biome, modClimates)
					|| set.stream().anyMatch(climate -> climate.matches(biome, modClimates))).orElse(true);
			boolean on = (enabled.contains(biome) || rule.enabled() && inClimate) && !disabled.contains(biome);
			rules.put(biome, rule.withEnabled(on));
		}
		if (!settings.isJsonObject()) {
			Finisterra.LOGGER.warn("{}: settings is not an object, ignored", source);
		}
		JsonObject changes = settings.isJsonObject() ? settings.getAsJsonObject() : new JsonObject();
		return overlay(start.withBiomeRules(rules), changes, source);
	}

	/** The settings with the given fields over them, corrected like the config file; biome rules merge field by field. */
	static FiniteWorldSettings overlay(FiniteWorldSettings base, JsonObject changes, String source) {
		JsonObject corrected = changes.deepCopy();
		ConfigCorrections.apply(corrected).forEach(message -> Finisterra.LOGGER.warn("{}: {}", source, message));
		corrected.remove(FiniteWorldSettings.WORLDGEN_VERSION);
		JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, base).getOrThrow().getAsJsonObject();
		if (base.biomeCellChunks() == FiniteWorldSettings.automaticBiomeCellChunks(base.islandChunks())) {
			// An automatic cell size follows the island size the changes may set.
			json.remove(CELL_SIZE);
		}
		corrected.entrySet().forEach(change -> {
			if (change.getKey().equals(BIOMES) && change.getValue() instanceof JsonObject rules) {
				JsonObject baseRules = json.getAsJsonObject(BIOMES);
				rules.entrySet().forEach(rule -> baseRules.add(rule.getKey(), mergedRule(baseRules.get(rule.getKey()), rule.getValue())));
			} else {
				json.add(change.getKey(), change.getValue());
			}
		});
		return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, json).resultOrPartial(error -> Finisterra.LOGGER.warn("{}: {}", source, error))
				.orElse(base);
	}

	private static JsonElement mergedRule(JsonElement base, JsonElement change) {
		if (!(base instanceof JsonObject baseRule) || !(change instanceof JsonObject changedFields)) {
			return change;
		}
		JsonObject merged = baseRule.deepCopy();
		changedFields.entrySet().forEach(field -> merged.add(field.getKey(), field.getValue()));
		return merged;
	}

	private static Set<ProfileClimate> climatesOf(List<String> names, String source) {
		Set<ProfileClimate> climates = EnumSet.noneOf(ProfileClimate.class);
		for (String name : names) {
			try {
				climates.add(ProfileClimate.valueOf(name.toUpperCase(Locale.ROOT)));
			} catch (IllegalArgumentException e) {
				Finisterra.LOGGER.warn("{}: unknown climate {}, ignored", source, name);
			}
		}
		return climates;
	}

	/**
	 * The biomes of the entries. An entry that matches none is named in the log if biomes of its namespace exist, as it is then
	 * likely a typo; entries of mods that are not installed stay quiet.
	 */
	private static Set<String> expand(List<String> entries, Collection<String> known, Function<String, Collection<String>> tagMembers,
			String source) {
		Set<String> namespaces = known.stream().map(Profile::namespace).collect(Collectors.toSet());
		Set<String> biomes = new HashSet<>();
		entries.forEach(entry -> {
			Collection<String> matches = entry.startsWith("#") ? tagMembers.apply(entry.substring(1))
					: known.contains(entry) ? List.of(entry) : List.of();
			if (matches.isEmpty() && namespaces.contains(namespace(entry))) {
				Finisterra.LOGGER.warn("{}: {} matches no biome, ignored", source, entry);
			}
			biomes.addAll(matches);
		});
		return biomes;
	}

	private static String namespace(String entry) {
		String id = entry.startsWith("#") ? entry.substring(1) : entry;
		int colon = id.indexOf(':');
		return colon < 0 ? "minecraft" : id.substring(0, colon);
	}

	/** The codec, naming a value it cannot read in the log; the lenient field then counts as missing. */
	private static <A> Codec<A> logged(String field, Codec<A> codec) {
		Decoder<A> decoder = new Decoder<>() {
			@Override
			public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
				return codec.decode(ops, input).ifError(error -> Finisterra.LOGGER.warn("Profile field {} ignored: {}", field, error.message()));
			}
		};
		return Codec.of(codec, decoder);
	}
}

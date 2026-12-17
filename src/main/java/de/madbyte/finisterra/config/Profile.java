package de.madbyte.finisterra.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.ExtraCodecs;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * A preset for the settings of new worlds, from a data pack ({@code data/<namespace>/finisterra/profile/}) or the config
 * folder. It is applied to the starting values: first the biome choice, then its settings, which read like
 * {@code settings.json}. Every field is optional and read leniently, so a broken profile never stops a world from loading.
 *
 * @param name          text component as JSON, read only for display
 * @param description   likewise
 * @param climates      the climates whose biomes stay on, see {@link ProfileClimate}; missing keeps all, an empty list none
 * @param enableBiomes  biomes and biome tags ({@code #c:is_desert}) switched on
 * @param disableBiomes biomes and biome tags switched off, over the others
 * @param settings      settings as in the config file; biome rules merge with the starting ones field by field
 */
public record Profile(Optional<JsonElement> name, Optional<JsonElement> description, Optional<List<String>> climates, List<String> enableBiomes,
		List<String> disableBiomes, JsonObject settings) {
	private static final String OCEANS = "minecraft:is_ocean";
	private static final Codec<List<String>> STRINGS = Codec.STRING.listOf();
	private static final Codec<JsonObject> JSON_OBJECT = ExtraCodecs.JSON.comapFlatMap(json -> json instanceof JsonObject object
			? DataResult.success(object) : DataResult.error(() -> "Not an object: " + json), Function.identity());

	public static final Codec<Profile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ExtraCodecs.JSON.lenientOptionalFieldOf("name").forGetter(Profile::name),
			ExtraCodecs.JSON.lenientOptionalFieldOf("description").forGetter(Profile::description),
			loggedField("climates", STRINGS).lenientOptionalFieldOf("climates").forGetter(Profile::climates),
			loggedField("enable_biomes", STRINGS).lenientOptionalFieldOf("enable_biomes", List.of()).forGetter(Profile::enableBiomes),
			loggedField("disable_biomes", STRINGS).lenientOptionalFieldOf("disable_biomes", List.of()).forGetter(Profile::disableBiomes),
			loggedField("settings", JSON_OBJECT).lenientOptionalFieldOf("settings", new JsonObject()).forGetter(Profile::settings)
	).apply(instance, Profile::new));

	/** @param source names the profile in the log */
	public FiniteWorldSettings apply(FiniteWorldSettings start, InstalledBiomes installed, String source) {
		BiomeSwitches switches = new BiomeSwitches(installed.resolve(enableBiomes, source), installed.resolve(disableBiomes, source),
				climates.map(names -> ProfileClimate.parse(names, source)), installed.modClimates(),
				Set.copyOf(installed.tagMembers().apply(OCEANS)));
		Map<String, BiomeRule> rules = new LinkedHashMap<>(start.biomeRules());
		for (String biome : installed.ids()) {
			BiomeRule rule = start.ruleFor(biome);
			rules.put(biome, rule.withEnabled(switches.switchedOn(biome, rule.enabled())));
		}
		return SettingsOverlay.over(start.withBiomeRules(rules), settings, source);
	}

	private static <A> Codec<A> loggedField(String name, Codec<A> codec) {
		return SettingsCodecs.loggingErrors("Profile field " + name, codec);
	}

	/**
	 * Whether a biome is on under the profile: switched off, switched on, or else on as before if its climate is kept.
	 *
	 * @param climates the climates kept, empty for all
	 * @param oceans   kept whatever their climate: the sea around the island follows the climate of the world, not the profile
	 */
	private record BiomeSwitches(Set<String> enabled, Set<String> disabled, Optional<Set<ProfileClimate>> climates,
			Map<String, ModBiomeClimate> modClimates, Set<String> oceans) {
		boolean switchedOn(String biome, boolean wasOn) {
			if (disabled.contains(biome)) {
				return false;
			}
			if (enabled.contains(biome)) {
				return true;
			}
			return wasOn && keptByClimates(biome);
		}

		private boolean keptByClimates(String biome) {
			return climates.isEmpty() || ProfileClimate.isNeutral(biome, modClimates) || oceans.contains(biome)
					|| climates.get().stream().anyMatch(climate -> climate.matches(biome, modClimates));
		}
	}
}

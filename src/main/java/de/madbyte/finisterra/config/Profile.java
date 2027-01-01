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
 * A preset for the settings of new worlds (docs/agents/configuration.md). Read leniently, so a broken profile never stops a world
 * from loading.
 *
 * @param name          text component as JSON
 * @param description   likewise
 * @param climates      climates whose biomes stay on; missing keeps all, an empty list none
 * @param enableBiomes  biome ids and tags ({@code #c:is_desert})
 * @param disableBiomes likewise, wins over the others
 * @param landWeight    weight of every land biome that is not random, so all are about equally common; missing keeps the weights
 * @param settings      fields of {@code settings.json}; biome rules merge field by field
 */
public record Profile(Optional<JsonElement> name, Optional<JsonElement> description, Optional<List<String>> climates, List<String> enableBiomes,
		List<String> disableBiomes, Optional<Integer> landWeight, JsonObject settings) {
	private static final String OCEANS = "minecraft:is_ocean";
	private static final String CAVES = "c:is_cave";
	private static final Codec<List<String>> STRINGS = Codec.STRING.listOf();
	private static final Codec<JsonObject> JSON_OBJECT = ExtraCodecs.JSON.comapFlatMap(json -> json instanceof JsonObject object
			? DataResult.success(object) : DataResult.error(() -> "Not an object: " + json), Function.identity());

	public static final Codec<Profile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ExtraCodecs.JSON.lenientOptionalFieldOf("name").forGetter(Profile::name),
			ExtraCodecs.JSON.lenientOptionalFieldOf("description").forGetter(Profile::description),
			loggedField("climates", STRINGS).lenientOptionalFieldOf("climates").forGetter(Profile::climates),
			loggedField("enable_biomes", STRINGS).lenientOptionalFieldOf("enable_biomes", List.of()).forGetter(Profile::enableBiomes),
			loggedField("disable_biomes", STRINGS).lenientOptionalFieldOf("disable_biomes", List.of()).forGetter(Profile::disableBiomes),
			loggedField("land_weight", Codec.intRange(BiomeRule.MIN_WEIGHT, BiomeRule.MAX_WEIGHT)).lenientOptionalFieldOf("land_weight")
					.forGetter(Profile::landWeight),
			loggedField("settings", JSON_OBJECT).lenientOptionalFieldOf("settings", new JsonObject()).forGetter(Profile::settings)
	).apply(instance, Profile::new));

	public FiniteWorldSettings apply(FiniteWorldSettings start, InstalledBiomes installed, String source) {
		BiomeSwitches switches = new BiomeSwitches(installed.resolve(enableBiomes, source), installed.resolve(disableBiomes, source),
				climates.map(names -> ProfileClimate.parse(names, source)), installed.modClimates(),
				Set.copyOf(installed.tagMembers().apply(OCEANS)), Set.copyOf(installed.tagMembers().apply(CAVES)));
		Map<String, BiomeRule> rules = new LinkedHashMap<>(start.biomeRules());
		for (String biome : installed.ids()) {
			BiomeRule rule = start.ruleFor(biome);
			int weight = rule.tier() != BiomeTier.RANDOM && switches.isLand(biome) ? landWeight.orElse(rule.weight()) : rule.weight();
			rules.put(biome, new BiomeRule(switches.switchedOn(biome, rule.enabled()), rule.tier(), weight));
		}
		return SettingsOverlay.over(start.withBiomeRules(rules), settings, source);
	}

	private static <A> Codec<A> loggedField(String name, Codec<A> codec) {
		return SettingsCodecs.loggingErrors("Profile field " + name, codec);
	}

	/** Oceans stay whatever their climate: the sea follows the climate of the world, not the profile. */
	private record BiomeSwitches(Set<String> enabled, Set<String> disabled, Optional<Set<ProfileClimate>> climates,
			Map<String, ModBiomeClimate> modClimates, Set<String> oceans, Set<String> caves) {
		boolean switchedOn(String biome, boolean wasOn) {
			if (disabled.contains(biome)) {
				return false;
			}
			if (enabled.contains(biome)) {
				return true;
			}
			return wasOn && keptByClimates(biome);
		}

		boolean isLand(String biome) {
			return !ProfileClimate.isNeutral(biome, modClimates) && !oceans.contains(biome) && !caves.contains(biome);
		}

		private boolean keptByClimates(String biome) {
			return climates.isEmpty() || ProfileClimate.isNeutral(biome, modClimates) || oceans.contains(biome)
					|| climates.get().stream().anyMatch(climate -> climate.matches(biome, modClimates));
		}
	}
}

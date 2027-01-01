package de.madbyte.finisterra.config;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The settings of a finite world, fixed when it is created and stored with it (docs/SETTINGS.md).
 *
 * @param islandChunks           mean width and length of the island, without the margin
 * @param oceanMarginChunks      open ocean on each side
 * @param islandRoundness        percent: 0 a square, 100 a circle
 * @param outlineDeformation     percent of the island size; the world grows by it
 * @param headlandReach          percent: how far headlands reach past the outline
 * @param biomeCellChunks        size of the biome cells
 * @param climateLayout          where the island is cold and warm
 * @param seaClimate             how warm the sea is
 * @param mountains              share of mountains and flat land
 * @param inlandWater            share of lakes and rivers
 * @param biomeVariety           how many biomes the island shows
 * @param wrapping               at the start; operators can switch it later
 * @param coastalSpawn           spawn on a beach instead of vanilla's spawn search
 * @param rockFormations         frequency of the rocks; off in worlds from before 1.1.0
 * @param guaranteeStructures    whether the sets in {@code #finisterra:guaranteed} start at least once
 * @param unguaranteedStructures sets left out of the guarantee
 * @param singleBiome            replaces all land biomes with cells, empty for off
 * @param hollowBiomes           biomes that only lie in mountain hollows, with the one around each (empty for none); none in old worlds
 * @param biomeRules             rule per biome id
 * @param worldgenVersion        terrain changes the world has, see {@link #CURRENT_WORLDGEN_VERSION}
 */
public record FiniteWorldSettings(int islandChunks, int oceanMarginChunks, int islandRoundness, int outlineDeformation, int headlandReach,
		int biomeCellChunks, ClimateLayout climateLayout, SeaClimate seaClimate, Mountains mountains, InlandWater inlandWater,
		BiomeVariety biomeVariety, boolean wrapping, boolean coastalSpawn, RockFrequency rockFormations, boolean guaranteeStructures,
		List<String> unguaranteedStructures, String singleBiome, Map<String, String> hollowBiomes, Map<String, BiomeRule> biomeRules,
		int worldgenVersion) {
	/** Worlds created before the field existed (1.0.x). */
	public static final int FIRST_WORLDGEN_VERSION = 0;
	/** What new worlds get; raised with every change to the terrain or layout of new worlds (docs/agents/configuration.md). */
	public static final int CURRENT_WORLDGEN_VERSION = 5;
	public static final String WORLDGEN_VERSION = "worldgen_version";
	public static final int MIN_ISLAND_CHUNKS = 32;
	public static final int MAX_ISLAND_CHUNKS = 512;
	public static final int MIN_OCEAN_MARGIN_CHUNKS = 2;
	public static final int MAX_OCEAN_MARGIN_CHUNKS = 64;
	public static final int MAX_ISLAND_ROUNDNESS = 100;
	public static final int MAX_OUTLINE_DEFORMATION = 50;
	/** The default up to 1.2.0; saved settings without the field keep it. */
	public static final int LEGACY_OUTLINE_DEFORMATION = 25;
	public static final int MAX_HEADLAND_REACH = 200;
	/** Smaller cells give biomes too small to play in; smaller stored values are raised. */
	public static final int MIN_BIOME_CELL_CHUNKS = 4;
	public static final int MAX_BIOME_CELL_CHUNKS = 16;
	private static final int SMALLEST_CELLS_UP_TO = 64;
	private static final int EIGHT_CHUNK_CELLS_AT = 128;
	/** Resolved on creation, so worlds always store a number. */
	public static final int AUTOMATIC = -1;

	public static final String OUTLINE_DEFORMATION = "outline_deformation";
	public static final String BIOME_CELL_SIZE = "biome_cell_size_chunks";
	public static final String ROCK_FORMATIONS = "rock_formations";
	public static final String HOLLOW_BIOMES = "hollow_biomes";
	public static final String BIOMES = "biomes";

	private static final IntField ISLAND_SIZE_FIELD = new IntField("island_size_chunks", MIN_ISLAND_CHUNKS, MAX_ISLAND_CHUNKS);
	private static final IntField OCEAN_MARGIN_FIELD = new IntField("ocean_margin_chunks", MIN_OCEAN_MARGIN_CHUNKS, MAX_OCEAN_MARGIN_CHUNKS);
	private static final IntField ROUNDNESS_FIELD = new IntField("island_roundness", 0, MAX_ISLAND_ROUNDNESS);
	private static final IntField DEFORMATION_FIELD = new IntField(OUTLINE_DEFORMATION, 0, MAX_OUTLINE_DEFORMATION);
	private static final IntField HEADLAND_REACH_FIELD = new IntField("headland_reach", 0, MAX_HEADLAND_REACH);
	private static final IntField CELL_SIZE_FIELD = new IntField(BIOME_CELL_SIZE, MIN_BIOME_CELL_CHUNKS, MAX_BIOME_CELL_CHUNKS);
	static final List<IntField> INT_FIELDS = List.of(ISLAND_SIZE_FIELD, OCEAN_MARGIN_FIELD, ROUNDNESS_FIELD, DEFORMATION_FIELD,
			HEADLAND_REACH_FIELD, CELL_SIZE_FIELD);
	public static final FiniteWorldSettings DEFAULT = new FiniteWorldSettings(96, 12, 75, 15, 100, AUTOMATIC, ClimateLayout.RANDOM,
			SeaClimate.AUTOMATIC, Mountains.NORMAL, InlandWater.NORMAL, BiomeVariety.NORMAL, true, true, RockFrequency.NORMAL, true, List.of(), "",
			Map.of("biomesoplenty:volcano", "biomesoplenty:volcanic_plains"), Map.of(), CURRENT_WORLDGEN_VERSION);

	/** The island's fields are a group of their own, as a record codec takes at most 16; all are written into the same flat object. */
	public static final Codec<FiniteWorldSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			IslandFields.CODEC.forGetter(IslandFields::of),
			SettingsCodecs.fieldWithDefault(ClimateLayout.CODEC, "climate_layout", DEFAULT.climateLayout)
					.forGetter(FiniteWorldSettings::climateLayout),
			SettingsCodecs.fieldWithDefault(SeaClimate.CODEC, "sea_climate", DEFAULT.seaClimate)
					.forGetter(FiniteWorldSettings::seaClimate),
			SettingsCodecs.fieldWithDefault(Mountains.CODEC, "mountains", DEFAULT.mountains)
					.forGetter(FiniteWorldSettings::mountains),
			SettingsCodecs.fieldWithDefault(InlandWater.CODEC, "inland_water", DEFAULT.inlandWater)
					.forGetter(FiniteWorldSettings::inlandWater),
			SettingsCodecs.fieldWithDefault(BiomeVariety.CODEC, "biome_variety", DEFAULT.biomeVariety)
					.forGetter(FiniteWorldSettings::biomeVariety),
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "wrapping", DEFAULT.wrapping)
					.forGetter(FiniteWorldSettings::wrapping),
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "coastal_spawn", DEFAULT.coastalSpawn)
					.forGetter(FiniteWorldSettings::coastalSpawn),
			SettingsCodecs.fieldWithDefault(RockFrequency.CODEC, ROCK_FORMATIONS, RockFrequency.OFF)
					.forGetter(FiniteWorldSettings::rockFormations),
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "guarantee_structures", DEFAULT.guaranteeStructures)
					.forGetter(FiniteWorldSettings::guaranteeStructures),
			SettingsCodecs.fieldWithDefault(Codec.STRING.listOf(), "unguaranteed_structures", DEFAULT.unguaranteedStructures)
					.forGetter(FiniteWorldSettings::unguaranteedStructures),
			SettingsCodecs.fieldWithDefault(Codec.STRING, "single_biome", DEFAULT.singleBiome)
					.forGetter(FiniteWorldSettings::singleBiome),
			SettingsCodecs.fieldWithDefault(Codec.unboundedMap(Codec.STRING, Codec.STRING), HOLLOW_BIOMES, Map.of())
					.forGetter(FiniteWorldSettings::hollowBiomes),
			SettingsCodecs.fieldWithDefault(Codec.unboundedMap(Codec.STRING, BiomeRule.CODEC), BIOMES, DEFAULT.biomeRules)
					.forGetter(FiniteWorldSettings::biomeRules),
			SettingsCodecs.fieldWithDefault(Codec.intRange(FIRST_WORLDGEN_VERSION, Integer.MAX_VALUE), WORLDGEN_VERSION, FIRST_WORLDGEN_VERSION)
					.forGetter(FiniteWorldSettings::worldgenVersion)
	).apply(instance, FiniteWorldSettings::of));

	private static FiniteWorldSettings of(IslandFields island, ClimateLayout climateLayout, SeaClimate seaClimate, Mountains mountains,
			InlandWater inlandWater, BiomeVariety biomeVariety, boolean wrapping, boolean coastalSpawn, RockFrequency rockFormations,
			boolean guaranteeStructures, List<String> unguaranteedStructures, String singleBiome, Map<String, String> hollowBiomes,
			Map<String, BiomeRule> biomeRules, int worldgenVersion) {
		return new FiniteWorldSettings(island.islandChunks, island.oceanMarginChunks, island.islandRoundness, island.outlineDeformation,
				island.headlandReach, island.biomeCellChunks, climateLayout, seaClimate, mountains, inlandWater, biomeVariety, wrapping,
				coastalSpawn, rockFormations, guaranteeStructures, unguaranteedStructures, singleBiome, hollowBiomes, biomeRules, worldgenVersion);
	}

	record IntField(String name, int min, int max) {
		MapCodec<Integer> withDefault(int defaultValue) {
			return SettingsCodecs.fieldWithDefault(Codec.intRange(min, max), name, defaultValue);
		}
	}

	private record IslandFields(int islandChunks, int oceanMarginChunks, int islandRoundness, int outlineDeformation, int headlandReach,
			int biomeCellChunks) {
		static final MapCodec<IslandFields> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
				ISLAND_SIZE_FIELD.withDefault(DEFAULT.islandChunks).forGetter(IslandFields::islandChunks),
				OCEAN_MARGIN_FIELD.withDefault(DEFAULT.oceanMarginChunks).forGetter(IslandFields::oceanMarginChunks),
				ROUNDNESS_FIELD.withDefault(DEFAULT.islandRoundness).forGetter(IslandFields::islandRoundness),
				DEFORMATION_FIELD.withDefault(LEGACY_OUTLINE_DEFORMATION).forGetter(IslandFields::outlineDeformation),
				HEADLAND_REACH_FIELD.withDefault(DEFAULT.headlandReach).forGetter(IslandFields::headlandReach),
				// The codec still reads smaller sizes, which are raised.
				SettingsCodecs.fieldWithDefault(Codec.intRange(1, MAX_BIOME_CELL_CHUNKS), BIOME_CELL_SIZE, AUTOMATIC)
						.forGetter(IslandFields::biomeCellChunks)
		).apply(instance, IslandFields::new));

		static IslandFields of(FiniteWorldSettings settings) {
			return new IslandFields(settings.islandChunks, settings.oceanMarginChunks, settings.islandRoundness, settings.outlineDeformation,
					settings.headlandReach, settings.biomeCellChunks);
		}
	}

	public FiniteWorldSettings {
		if (biomeCellChunks == AUTOMATIC) {
			biomeCellChunks = automaticBiomeCellChunks(islandChunks);
		}
		biomeCellChunks = Math.max(biomeCellChunks, MIN_BIOME_CELL_CHUNKS);
		unguaranteedStructures = List.copyOf(unguaranteedStructures);
		hollowBiomes = Map.copyOf(hollowBiomes);
		biomeRules = Map.copyOf(biomeRules);
	}

	public boolean guarantees(String structureSet) {
		return guaranteeStructures && !unguaranteedStructures.contains(structureSet);
	}

	/** The biome around the hollow of this one, empty for none; null if it does not lie in a hollow, as every required biome. */
	public @Nullable String aroundHollow(String biome) {
		return ruleFor(biome).tier() == BiomeTier.REQUIRED ? null : hollowBiomes.get(biome);
	}

	/** Small islands need small cells to fit their biomes: 4 chunks up to 64, 8 at 128, 10 at 512, linear in between. */
	public static int automaticBiomeCellChunks(int islandChunks) {
		double cells = islandChunks <= EIGHT_CHUNK_CELLS_AT
				? 4.0 + 4.0 * Math.max(0, islandChunks - SMALLEST_CELLS_UP_TO) / (EIGHT_CHUNK_CELLS_AT - SMALLEST_CELLS_UP_TO)
				: 8.0 + 2.0 * (islandChunks - EIGHT_CHUNK_CELLS_AT) / (MAX_ISLAND_CHUNKS - EIGHT_CHUNK_CELLS_AT);
		return (int) Math.round(cells);
	}

	/** The deformation as players see it: 0 to 100 % of its strongest setting. */
	public static int deformationPercent(int outlineDeformation) {
		return outlineDeformation * 100 / MAX_OUTLINE_DEFORMATION;
	}

	/** The island size is the mean of the deformed outline, whose outermost points lie half the deformation beyond it on either side. */
	public int worldChunks() {
		return Math.ceilDiv(islandChunks * (100 + outlineDeformation), 100) + 2 * oceanMarginChunks;
	}

	public int worldBlocks() {
		return worldChunks() * 16;
	}

	JsonObject toJson() {
		return CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow().getAsJsonObject();
	}

	public BiomeRule ruleFor(String biome) {
		BiomeRule rule = biomeRules.get(biome);
		return rule != null ? rule : DefaultBiomeRules.ruleFor(biome);
	}

	/** So that saved worlds never depend on default rules that may change. */
	public FiniteWorldSettings withExplicitRules(Collection<String> biomes) {
		Map<String, BiomeRule> explicit = new LinkedHashMap<>();
		biomes.forEach(biome -> explicit.put(biome, ruleFor(biome)));
		explicit.putAll(biomeRules);
		return withBiomeRules(explicit);
	}

	public FiniteWorldSettings withAllBiomesEnabled() {
		Map<String, BiomeRule> enabled = new LinkedHashMap<>();
		biomeRules.forEach((biome, rule) -> enabled.put(biome, rule.withEnabled(true)));
		return withBiomeRules(enabled);
	}

	public FiniteWorldSettings withBiomesDisabled(Collection<String> biomes) {
		Map<String, BiomeRule> rules = new LinkedHashMap<>(biomeRules);
		biomes.forEach(biome -> rules.put(biome, ruleFor(biome).withEnabled(false)));
		return withBiomeRules(rules);
	}

	FiniteWorldSettings withBiomeRules(Map<String, BiomeRule> rules) {
		return new FiniteWorldSettings(islandChunks, oceanMarginChunks, islandRoundness, outlineDeformation, headlandReach,
				biomeCellChunks, climateLayout, seaClimate, mountains, inlandWater, biomeVariety, wrapping, coastalSpawn, rockFormations,
				guaranteeStructures, unguaranteedStructures, singleBiome, hollowBiomes, rules, worldgenVersion);
	}
}

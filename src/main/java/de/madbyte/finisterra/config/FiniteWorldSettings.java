package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings of a finite world, fixed when it is created and stored with it.
 *
 * @param islandChunks       mean width and length of the island in chunks, without the ocean margin
 * @param oceanMarginChunks  open ocean between the island and the world edge on each side
 * @param islandRoundness    shape of the outline in percent: 0 a square, 100 a circle
 * @param outlineDeformation how far the outline bulges around the island size, in percent of it; the world grows by it
 * @param headlandReach      how far headlands reach out past the outline, in percent
 * @param biomeCellChunks    size of the biome cells; missing when decoded means automatic by the island size
 * @param inlandWater        how much of the island lakes and rivers take
 * @param wrapping           whether the world wraps from the start; operators can switch it later (the wrap state)
 * @param coastalSpawn       whether players start on a beach instead of where vanilla's spawn search puts them
 * @param guaranteeStructures    whether the structure sets in {@code #finisterra:guaranteed} start at least once, see {@link #guarantees}
 * @param unguaranteedStructures structure sets left out of the guarantee, which stay vanilla
 * @param singleBiome        land biome that every land biome with cells hands its climate to, empty for off
 * @param biomeRules         rule per biome id, see {@link #ruleFor}
 */
public record FiniteWorldSettings(int islandChunks, int oceanMarginChunks, int islandRoundness, int outlineDeformation, int headlandReach,
		int biomeCellChunks, ClimateLayout climateLayout, Mountains mountains, InlandWater inlandWater, boolean wrapping,
		boolean coastalSpawn, boolean guaranteeStructures, List<String> unguaranteedStructures, String singleBiome,
		Map<String, BiomeRule> biomeRules) {
	public static final int MIN_ISLAND_CHUNKS = 48;
	public static final int MAX_ISLAND_CHUNKS = 512;
	public static final int MIN_OCEAN_MARGIN_CHUNKS = 2;
	public static final int MAX_OCEAN_MARGIN_CHUNKS = 64;
	public static final int MAX_ISLAND_ROUNDNESS = 100;
	public static final int MAX_OUTLINE_DEFORMATION = 50;
	public static final int MAX_HEADLAND_REACH = 200;
	/** Smaller cells give biomes too small to play in; smaller stored values are raised. */
	public static final int MIN_BIOME_CELL_CHUNKS = 4;
	public static final int MAX_BIOME_CELL_CHUNKS = 16;
	/** Stands for {@link #automaticBiomeCellChunks}; resolved on creation, so worlds always store a number. */
	public static final int AUTOMATIC = -1;
	public static final FiniteWorldSettings DEFAULT = new FiniteWorldSettings(96, 16, 75, 25, 100, AUTOMATIC, ClimateLayout.RANDOM,
			Mountains.NORMAL, InlandWater.NORMAL, true, true, true, List.of(), "", Map.of());

	public static final Codec<FiniteWorldSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_ISLAND_CHUNKS, MAX_ISLAND_CHUNKS), "island_size_chunks", DEFAULT.islandChunks)
					.forGetter(FiniteWorldSettings::islandChunks),
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_OCEAN_MARGIN_CHUNKS, MAX_OCEAN_MARGIN_CHUNKS), "ocean_margin_chunks",
					DEFAULT.oceanMarginChunks).forGetter(FiniteWorldSettings::oceanMarginChunks),
			SettingsCodecs.fieldWithDefault(Codec.intRange(0, MAX_ISLAND_ROUNDNESS), "island_roundness", DEFAULT.islandRoundness)
					.forGetter(FiniteWorldSettings::islandRoundness),
			SettingsCodecs.fieldWithDefault(Codec.intRange(0, MAX_OUTLINE_DEFORMATION), "outline_deformation", DEFAULT.outlineDeformation)
					.forGetter(FiniteWorldSettings::outlineDeformation),
			SettingsCodecs.fieldWithDefault(Codec.intRange(0, MAX_HEADLAND_REACH), "headland_reach", DEFAULT.headlandReach)
					.forGetter(FiniteWorldSettings::headlandReach),
			// The codec still reads smaller sizes, which are raised.
			SettingsCodecs.fieldWithDefault(Codec.intRange(1, MAX_BIOME_CELL_CHUNKS), "biome_cell_size_chunks", AUTOMATIC)
					.forGetter(FiniteWorldSettings::biomeCellChunks),
			SettingsCodecs.fieldWithDefault(ClimateLayout.CODEC, "climate_layout", DEFAULT.climateLayout)
					.forGetter(FiniteWorldSettings::climateLayout),
			SettingsCodecs.fieldWithDefault(Mountains.CODEC, "mountains", DEFAULT.mountains)
					.forGetter(FiniteWorldSettings::mountains),
			SettingsCodecs.fieldWithDefault(InlandWater.CODEC, "inland_water", DEFAULT.inlandWater)
					.forGetter(FiniteWorldSettings::inlandWater),
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "wrapping", DEFAULT.wrapping)
					.forGetter(FiniteWorldSettings::wrapping),
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "coastal_spawn", DEFAULT.coastalSpawn)
					.forGetter(FiniteWorldSettings::coastalSpawn),
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "guarantee_structures", DEFAULT.guaranteeStructures)
					.forGetter(FiniteWorldSettings::guaranteeStructures),
			SettingsCodecs.fieldWithDefault(Codec.STRING.listOf(), "unguaranteed_structures", DEFAULT.unguaranteedStructures)
					.forGetter(FiniteWorldSettings::unguaranteedStructures),
			SettingsCodecs.fieldWithDefault(Codec.STRING, "single_biome", DEFAULT.singleBiome)
					.forGetter(FiniteWorldSettings::singleBiome),
			SettingsCodecs.fieldWithDefault(Codec.unboundedMap(Codec.STRING, BiomeRule.CODEC), "biomes", DEFAULT.biomeRules)
					.forGetter(FiniteWorldSettings::biomeRules)
	).apply(instance, FiniteWorldSettings::new));

	public FiniteWorldSettings {
		if (biomeCellChunks == AUTOMATIC) {
			biomeCellChunks = automaticBiomeCellChunks(islandChunks);
		}
		biomeCellChunks = Math.max(biomeCellChunks, MIN_BIOME_CELL_CHUNKS);
		unguaranteedStructures = List.copyOf(unguaranteedStructures);
		biomeRules = Map.copyOf(biomeRules);
	}

	/** Whether a structure set of {@code #finisterra:guaranteed} is guaranteed in this world. */
	public boolean guarantees(String structureSet) {
		return guaranteeStructures && !unguaranteedStructures.contains(structureSet);
	}

	/** Small islands need small cells to fit their biomes: 4 chunks at 48, 8 at 104, 10 at 512, linear in between. */
	public static int automaticBiomeCellChunks(int islandChunks) {
		double cells = islandChunks <= 104
				? 4.0 + 4.0 * (islandChunks - MIN_ISLAND_CHUNKS) / (104 - MIN_ISLAND_CHUNKS)
				: 8.0 + 2.0 * (islandChunks - 104) / (MAX_ISLAND_CHUNKS - 104);
		return (int) Math.round(cells);
	}

	/**
	 * Width and length of the whole world, the square that wraps. The island size is the mean of the deformed outline,
	 * whose outermost points lie half the deformation beyond it on either side.
	 */
	public int worldChunks() {
		return Math.ceilDiv(islandChunks * (100 + outlineDeformation), 100) + 2 * oceanMarginChunks;
	}

	public int worldBlocks() {
		return worldChunks() * 16;
	}

	/** The stored rule, or the default for biomes without one. */
	public BiomeRule ruleFor(String biome) {
		BiomeRule rule = biomeRules.get(biome);
		return rule != null ? rule : DefaultBiomeRules.ruleFor(biome);
	}

	/** With an explicit rule for every given biome, so that saved worlds never depend on default rules that may change. */
	public FiniteWorldSettings withExplicitRules(Collection<String> biomes) {
		Map<String, BiomeRule> explicit = new LinkedHashMap<>();
		biomes.forEach(biome -> explicit.put(biome, ruleFor(biome)));
		explicit.putAll(biomeRules);
		return withBiomeRules(explicit);
	}

	/** With every biome enabled, tiers and weights kept. */
	public FiniteWorldSettings withAllBiomesEnabled() {
		Map<String, BiomeRule> enabled = new LinkedHashMap<>();
		biomeRules.forEach((biome, rule) -> enabled.put(biome, rule.withEnabled(true)));
		return withBiomeRules(enabled);
	}

	private FiniteWorldSettings withBiomeRules(Map<String, BiomeRule> rules) {
		return new FiniteWorldSettings(islandChunks, oceanMarginChunks, islandRoundness, outlineDeformation, headlandReach, biomeCellChunks,
				climateLayout, mountains, inlandWater, wrapping, coastalSpawn, guaranteeStructures, unguaranteedStructures, singleBiome, rules);
	}
}

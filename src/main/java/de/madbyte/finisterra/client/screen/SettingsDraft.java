package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.CoastalCliffs;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.RockFrequency;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Mutable copy of the settings that the options of the screen edit. */
final class SettingsDraft {
	int islandChunks;
	int oceanMarginChunks;
	int islandRoundness;
	/** {@link FiniteWorldSettings#AUTOMATIC} while the cell size follows the island size. */
	int biomeCellChunks;
	ClimateLayout climateLayout;
	Mountains mountains;
	InlandWater inlandWater;
	BiomeVariety biomeVariety;
	boolean wrapping;
	boolean coastalSpawn;
	RockFrequency rockFormations;
	CoastalCliffs coastalCliffs;
	/** Empty for off. */
	String singleBiome;
	final Set<String> unguaranteedStructures = new LinkedHashSet<>();
	final Map<String, BiomeRule> biomeRules = new LinkedHashMap<>();
	/** Not in the screen; kept as they came. */
	private final int outlineDeformation;
	private final int headlandReach;

	/**
	 * @param guaranteedStructures the structure sets the screen lists; those the settings leave out of the guarantee stay out
	 */
	SettingsDraft(FiniteWorldSettings settings, Collection<String> biomes, Collection<String> guaranteedStructures) {
		islandChunks = settings.islandChunks();
		oceanMarginChunks = settings.oceanMarginChunks();
		islandRoundness = settings.islandRoundness();
		biomeCellChunks = settings.biomeCellChunks() == FiniteWorldSettings.automaticBiomeCellChunks(settings.islandChunks())
				? FiniteWorldSettings.AUTOMATIC
				: settings.biomeCellChunks();
		climateLayout = settings.climateLayout();
		mountains = settings.mountains();
		inlandWater = settings.inlandWater();
		biomeVariety = settings.biomeVariety();
		wrapping = settings.wrapping();
		coastalSpawn = settings.coastalSpawn();
		rockFormations = settings.rockFormations();
		coastalCliffs = settings.coastalCliffs();
		singleBiome = settings.singleBiome();
		settings.unguaranteedStructures().forEach(unguaranteedStructures::add);
		guaranteedStructures.stream().filter(set -> !settings.guarantees(set)).forEach(unguaranteedStructures::add);
		biomes.forEach(biome -> biomeRules.put(biome, settings.ruleFor(biome)));
		outlineDeformation = settings.outlineDeformation();
		headlandReach = settings.headlandReach();
	}

	boolean automaticCellSize() {
		return biomeCellChunks == FiniteWorldSettings.AUTOMATIC;
	}

	/** The guarantee as a whole stays on; the screen switches the structure sets one by one. */
	FiniteWorldSettings toSettings() {
		return new FiniteWorldSettings(islandChunks, oceanMarginChunks, islandRoundness, outlineDeformation, headlandReach, coastalCliffs,
				biomeCellChunks, climateLayout, mountains, inlandWater, biomeVariety, wrapping, coastalSpawn, rockFormations, true,
				List.copyOf(unguaranteedStructures), singleBiome, biomeRules, FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
	}
}

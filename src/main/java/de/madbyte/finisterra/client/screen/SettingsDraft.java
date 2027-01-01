package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.RockFrequency;
import de.madbyte.finisterra.config.SeaClimate;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

/** Mutable copy of the settings that the options of the screen edit. */
final class SettingsDraft {
	int islandChunks;
	int oceanMarginChunks;
	int islandRoundness;
	int outlineDeformation;
	int headlandReach;
	/** {@link FiniteWorldSettings#AUTOMATIC} while the cell size follows the island size. */
	int biomeCellChunks;
	ClimateLayout climateLayout;
	SeaClimate seaClimate;
	Mountains mountains;
	InlandWater inlandWater;
	BiomeVariety biomeVariety;
	boolean wrapping;
	boolean coastalSpawn;
	RockFrequency rockFormations;
	boolean guaranteeStructures;
	/** Empty for off. */
	String singleBiome;
	/** Sorted, as settings with the same sets in another order would not be equal. */
	final SortedSet<String> unguaranteedStructures = new TreeSet<>();
	/** Not on the screen, only from profiles and the config. */
	Map<String, String> hollowBiomes;
	final Map<String, BiomeRule> biomeRules = new LinkedHashMap<>();

	/** Of the structure sets left out of the guarantee, those the screen does not list stay out. */
	SettingsDraft(FiniteWorldSettings settings, Collection<String> biomes, Collection<String> guaranteedStructures) {
		islandChunks = settings.islandChunks();
		oceanMarginChunks = settings.oceanMarginChunks();
		islandRoundness = settings.islandRoundness();
		outlineDeformation = settings.outlineDeformation();
		headlandReach = settings.headlandReach();
		biomeCellChunks = settings.biomeCellChunks() == FiniteWorldSettings.automaticBiomeCellChunks(settings.islandChunks())
				? FiniteWorldSettings.AUTOMATIC
				: settings.biomeCellChunks();
		climateLayout = settings.climateLayout();
		seaClimate = settings.seaClimate();
		mountains = settings.mountains();
		inlandWater = settings.inlandWater();
		biomeVariety = settings.biomeVariety();
		wrapping = settings.wrapping();
		coastalSpawn = settings.coastalSpawn();
		rockFormations = settings.rockFormations();
		guaranteeStructures = settings.guaranteeStructures();
		singleBiome = settings.singleBiome();
		hollowBiomes = settings.hollowBiomes();
		guaranteedStructures.stream().filter(set -> !settings.guarantees(set)).forEach(unguaranteedStructures::add);
		biomes.forEach(biome -> biomeRules.put(biome, settings.ruleFor(biome)));
	}

	boolean automaticCellSize() {
		return biomeCellChunks == FiniteWorldSettings.AUTOMATIC;
	}

	FiniteWorldSettings toSettings() {
		return new FiniteWorldSettings(islandChunks, oceanMarginChunks, islandRoundness, outlineDeformation, headlandReach,
				biomeCellChunks, climateLayout, seaClimate, mountains, inlandWater, biomeVariety, wrapping, coastalSpawn, rockFormations,
				guaranteeStructures, List.copyOf(unguaranteedStructures), singleBiome, hollowBiomes, biomeRules,
				FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
	}
}

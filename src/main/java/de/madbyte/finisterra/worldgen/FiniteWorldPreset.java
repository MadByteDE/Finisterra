package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;

import java.util.Optional;
import java.util.function.Function;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

//? if >=26.1 {
import net.minecraft.core.HolderLookup;
//?} else {
/*import net.minecraft.core.RegistryAccess;
*///?}

/** The "Finite Island" world preset and how the settings of a world are changed before it is created. */
public final class FiniteWorldPreset {
	public static final ResourceKey<WorldPreset> KEY = ResourceKey.create(Registries.WORLD_PRESET, Finisterra.id("finite_island"));

	private FiniteWorldPreset() {
	}

	public static Optional<FiniteBiomeSource> biomeSourceOf(WorldDimensions dimensions) {
		return dimensions.overworld().getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source) : Optional.empty();
	}

	/** With new settings for the overworld of a finite world; other dimensions are returned as they are. */
	//? if >=26.1 {
	public static WorldDimensions withSettings(WorldDimensions dimensions, HolderLookup.Provider registries,
	//?} else {
	/*public static WorldDimensions withSettings(WorldDimensions dimensions, RegistryAccess registries,
	*///?}
			Function<FiniteBiomeSource, FiniteWorldSettings> settings) {
		if (!(dimensions.overworld() instanceof NoiseBasedChunkGenerator noise) || !(noise.getBiomeSource() instanceof FiniteBiomeSource source)) {
			return dimensions;
		}
		FiniteWorldSettings changedSettings = settings.apply(source);
		if (changedSettings.equals(source.settings())) {
			return dimensions;
		}
		FiniteBiomeSource changed = source.withSettings(changedSettings);
		return dimensions.replaceOverworldGenerator(registries, new NoiseBasedChunkGenerator(changed, noise.generatorSettings()));
	}

	/** A finite world created anew from a saved one takes the biome mods installed now, like the data packs vanilla adds. */
	//? if >=26.1 {
	public static WorldDimensions withInstalledBiomeMods(WorldDimensions dimensions, HolderLookup.Provider registries) {
	//?} else {
	/*public static WorldDimensions withInstalledBiomeMods(WorldDimensions dimensions, RegistryAccess registries) {
	*///?}
		if (!(dimensions.overworld() instanceof NoiseBasedChunkGenerator noise) || !(noise.getBiomeSource() instanceof FiniteBiomeSource source)) {
			return dimensions;
		}
		return source.withInstalledBiomeMods()
				.map(changed -> dimensions.replaceOverworldGenerator(registries, new NoiseBasedChunkGenerator(changed, noise.generatorSettings())))
				.orElse(dimensions);
	}
}

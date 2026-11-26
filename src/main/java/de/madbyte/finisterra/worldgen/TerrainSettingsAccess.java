package de.madbyte.finisterra.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/** Implemented by {@code NoiseBasedChunkGenerator} through a mixin. */
public interface TerrainSettingsAccess {
	/**
	 * The noise settings the terrain is generated with: the finite ones for finite worlds, the stored ones otherwise.
	 * Unlike {@code generatorSettings()}, never meant to be stored or used to create a new generator.
	 */
	Holder<NoiseGeneratorSettings> finisterra$terrainSettings();
}

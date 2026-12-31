package de.madbyte.finisterra.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/** Implemented by {@code NoiseBasedChunkGenerator} through a mixin. */
public interface TerrainSettingsAccess {
	/** The finite settings for finite worlds, the stored ones otherwise. Never store them or create a new generator with them. */
	Holder<NoiseGeneratorSettings> finisterra$terrainSettings();
}

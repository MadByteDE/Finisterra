package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.biome.TerrainWindow;

// 26.x only, left out of the 1.21.1 builds; 1.21.1 has legacy.WindowFunction.
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** Samples another sampler at the island's {@link TerrainWindow} in the vanilla world. */
public record WindowSampler(DensitySampler input, int shiftX, int shiftZ) implements DensitySampler {
	public static DensitySampler of(DensitySampler input, TerrainWindow window) {
		return window.equals(TerrainWindow.ORIGIN) ? input : new WindowSampler(input, window.x(), window.z());
	}

	@Override
	public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
		return input.sampleValue(context, blockX + shiftX, blockY, blockZ + shiftZ);
	}

	@Override
	public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
		input.sampleVolume(context, outputBuffer, new DensityVolume(volume.sizeX(), volume.sizeY(), volume.sizeZ(), volume.minBlockX() + shiftX,
				volume.minBlockY(), volume.minBlockZ() + shiftZ, volume.stepBlockX(), volume.stepBlockY(), volume.stepBlockZ()));
	}
}

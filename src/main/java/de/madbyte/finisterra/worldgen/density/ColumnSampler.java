package de.madbyte.finisterra.worldgen.density;

// 26.x only, left out of the 1.21.1 builds; 1.21.1 has legacy.ColumnFunction.
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** Applies a {@link ColumnTransform} to the values of another sampler. */
public record ColumnSampler(DensitySampler input, ColumnTransform transform) implements DensitySampler {
	@Override
	public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
		return transform.apply(input.sampleValue(context, blockX, blockY, blockZ), blockX, blockZ);
	}

	@Override
	public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
		input.sampleVolume(context, outputBuffer, volume);
		// The volume's own index, as the buffer layout differs between versions.
		for (int x = 0; x < volume.sizeX(); x++) {
			int blockX = volume.blockX(x);
			for (int z = 0; z < volume.sizeZ(); z++) {
				ColumnTransform.ValueFunction function = transform.column(blockX, volume.blockZ(z));
				for (int y = 0; y < volume.sizeY(); y++) {
					int index = volume.indexUnchecked(x, y, z);
					outputBuffer.set(index, function.apply(outputBuffer.get(index)));
				}
			}
		}
	}
}

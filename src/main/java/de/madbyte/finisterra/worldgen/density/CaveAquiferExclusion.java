package de.madbyte.finisterra.worldgen.density;

import com.mojang.serialization.MapCodec;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Vanilla keeps aquifers out of its deep dark (no water or lava, ancient cities stay dry) by the terrain's erosion and
 * depth. Spots of bottom biomes (see {@link CaveSpots}) change only the climate biomes are chosen with, so they are
 * excluded here as well. 26.x only; 1.21.1 decides this inside its aquifer. Runtime-only like {@link ClimateFunction}.
 */
public record CaveAquiferExclusion(DensityFunction input, LayoutProvider layouts, VanillaTerrain terrain) implements DensityFunction {
	/** Any positive value excludes the aquifer. */
	private static final float EXCLUDED = 1.0F;

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(input.compileSampler(context), ClimateFunction.layout(layouts, terrain, context).caveSpots());
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		DensityFunction rewritten = rule.rewrite(input);
		return rewritten == input ? this : new CaveAquiferExclusion(rewritten, layouts, terrain);
	}

	@Override
	public Interval range() {
		return Interval.encapsulating(input.range(), Interval.of(EXCLUDED, EXCLUDED));
	}

	@Override
	public @Axes int domainAxes() {
		return AXIS_X | AXIS_Y | AXIS_Z;
	}

	@Override
	public MapCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("CaveAquiferExclusion is runtime-only and cannot be serialized");
	}

	/** Cheap parts only: vanilla looks up samplers by function for every chunk. */
	@Override
	public int hashCode() {
		return layouts.hashCode();
	}

	private record Sampler(DensitySampler input, CaveSpots spots) implements DensitySampler {
		@Override
		public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
			float value = input.sampleValue(context, blockX, blockY, blockZ);
			CaveSpots.Spot spot = spots.spotAt(blockX, blockZ);
			return spot != null && CaveSpots.isDryBottom(spot, blockY) ? Math.max(value, EXCLUDED) : value;
		}

		/** The spot once per column; same z, x, y order as the naive volume. */
		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
			input.sampleVolume(context, outputBuffer, volume);
			if (spots.spots().isEmpty()) {
				return;
			}
			int index = 0;
			for (int z = 0; z < volume.sizeZ(); z++) {
				int blockZ = volume.blockZ(z);
				for (int x = 0; x < volume.sizeX(); x++) {
					CaveSpots.Spot spot = spots.spotAt(volume.blockX(x), blockZ);
					for (int y = 0; y < volume.sizeY(); y++) {
						if (spot != null && CaveSpots.isDryBottom(spot, volume.blockY(y))) {
							outputBuffer.set(index, Math.max(outputBuffer.get(index), EXCLUDED));
						}
						index++;
					}
				}
			}
		}
	}
}

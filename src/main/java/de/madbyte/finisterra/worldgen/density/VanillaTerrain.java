package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.TerrainSampler;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

//? if >=26.1 {
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
//?} else {
/*import de.madbyte.finisterra.legacy.SeededVisitor;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
*///?}

/**
 * The vanilla climate functions, which the biome layout samples before any chunk exists. They are not part of the
 * router, so nothing prepares their caches; caches and references are stripped before compiling them directly.
 */
public record VanillaTerrain(Map<ClimateParameter, DensityFunction> functions) {
	public VanillaTerrain {
		functions = Map.copyOf(functions);
	}

	//? if >=26.1 {
	private static final DfRewriteRule UNCACHED = new DfRewriteRule() {
		@Override
		public DensityFunction rewrite(DensityFunction function) {
			DensityFunction inlined = DfRewriteRule.INLINE_REFERENCE.rewrite(function);
			if (inlined != function) {
				return rewrite(inlined);
			}
			return function instanceof CacheFunction(DensityFunction input) ? rewrite(input) : function.rewriteChildren(this);
		}
	};

	public TerrainSampler compile(DensityFunction.CompileContext context) {
		Map<ClimateParameter, DensitySampler> samplers = new EnumMap<>(ClimateParameter.class);
		functions.forEach((parameter, function) -> samplers.put(parameter, UNCACHED.rewrite(function).compileSampler(context)));
		return (parameter, x, z) -> samplers.get(parameter).sampleValue(SamplerContext.EMPTY_UNCACHED, (int) Math.floor(x), 0, (int) Math.floor(z));
	}
	//?} else {
	/*public TerrainSampler compile(SeededVisitor seeded) {
		DensityFunction.Visitor uncached = new DensityFunction.Visitor() {
			@Override
			public DensityFunction apply(DensityFunction function) {
				DensityFunction wired = seeded.apply(function);
				if (wired instanceof DensityFunctions.HolderHolder reference) {
					return reference.function().value();
				}
				return wired instanceof DensityFunctions.MarkerOrMarked marker ? marker.wrapped() : wired;
			}

			@Override
			public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder noise) {
				return seeded.visitNoise(noise);
			}
		};
		Map<ClimateParameter, DensityFunction> wired = new EnumMap<>(ClimateParameter.class);
		functions.forEach((parameter, function) -> wired.put(parameter, function.mapAll(uncached)));
		return (parameter, x, z) -> (float) wired.get(parameter).compute(
				new DensityFunction.SinglePointContext((int) Math.floor(x), 0, (int) Math.floor(z)));
	}
	*///?}
}

package de.madbyte.finisterra.worldgen.density;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;

/**
 * Compares by identity like a registry reference: vanilla looks up samplers by function for every chunk, and the hash would walk down
 * to the vanilla splines. 26.x only.
 */
final class ReplacedReference implements RuntimeFunction {
	private final DensityFunction input;

	ReplacedReference(DensityFunction input) {
		this.input = input;
	}

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return input.compileSampler(context);
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		DensityFunction rewritten = rule.rewrite(input);
		return rewritten == input ? this : new ReplacedReference(rewritten);
	}

	@Override
	public Interval range() {
		return input.range();
	}

	@Override
	public @Axes int domainAxes() {
		return input.domainAxes();
	}
}

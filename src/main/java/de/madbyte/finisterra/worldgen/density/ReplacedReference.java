package de.madbyte.finisterra.worldgen.density;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;

/**
 * Stands where vanilla had a registry reference and, like one, compares by identity. Vanilla looks up compiled samplers
 * by function for every chunk; without it, the hash walks the replaced functions down to their vanilla splines. 26.x
 * only.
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

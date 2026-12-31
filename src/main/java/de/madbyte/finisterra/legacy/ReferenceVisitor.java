package de.madbyte.finisterra.legacy;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import org.jspecify.annotations.Nullable;

/**
 * May replace registry references before their functions are visited: 1.21.1 maps the children first and passes a reference on without
 * its key (see {@code HolderHolderMixin}, {@code SplineCoordinateMixin}).
 */
@FunctionalInterface
public interface ReferenceVisitor extends DensityFunction.Visitor {
	/** Null to visit the reference as usual. */
	@Nullable DensityFunction replace(DensityFunctions.HolderHolder reference);

	@Override
	default DensityFunction apply(DensityFunction function) {
		return function;
	}
}

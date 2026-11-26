package de.madbyte.finisterra.legacy;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import org.jspecify.annotations.Nullable;

/**
 * A visitor that may replace registry references before their functions are visited: 1.21.1 maps the children first and
 * passes a reference on without its registry key, so a replacement by key has to come earlier (see {@code HolderHolderMixin},
 * {@code SplineCoordinateMixin}). Everything else stays as it is.
 */
@FunctionalInterface
public interface ReferenceVisitor extends DensityFunction.Visitor {
	/** The replacement of a reference, or null to visit it as usual. */
	@Nullable DensityFunction replace(DensityFunctions.HolderHolder reference);

	@Override
	default DensityFunction apply(DensityFunction function) {
		return function;
	}
}

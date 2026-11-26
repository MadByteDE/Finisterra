package de.madbyte.finisterra.legacy.mixin;

import de.madbyte.finisterra.legacy.ReferenceVisitor;

import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Splines (offset, factor, jaggedness) hold their inputs as plain holders; a {@link ReferenceVisitor} replaces those as well. */
@Mixin(DensityFunctions.Spline.Coordinate.class)
abstract class SplineCoordinateMixin {
	@Shadow
	@Final
	private Holder<DensityFunction> function;

	@Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
	private void finisterra$replaceReference(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunctions.Spline.Coordinate> cir) {
		if (visitor instanceof ReferenceVisitor references) {
			DensityFunction replacement = references.replace(new DensityFunctions.HolderHolder(function));
			if (replacement != null) {
				Holder<DensityFunction> holder = replacement instanceof DensityFunctions.HolderHolder(Holder<DensityFunction> kept)
						? kept : Holder.direct(replacement);
				cir.setReturnValue(new DensityFunctions.Spline.Coordinate(holder));
			}
		}
	}
}

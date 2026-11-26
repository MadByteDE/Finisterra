package de.madbyte.finisterra.legacy.mixin;

import de.madbyte.finisterra.legacy.ReferenceVisitor;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets a {@link ReferenceVisitor} replace a registry reference while its key is still known. */
@Mixin(DensityFunctions.HolderHolder.class)
abstract class HolderHolderMixin {
	@Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
	private void finisterra$replaceReference(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> cir) {
		if (visitor instanceof ReferenceVisitor references) {
			DensityFunction replacement = references.replace((DensityFunctions.HolderHolder) (Object) this);
			if (replacement != null) {
				cir.setReturnValue(replacement);
			}
		}
	}
}

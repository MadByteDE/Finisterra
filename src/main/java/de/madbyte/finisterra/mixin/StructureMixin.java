package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.structure.MansionFoundation;
import de.madbyte.finisterra.worldgen.structure.ShoreSide;

import java.util.Optional;

import net.minecraft.world.level.levelgen.structure.Structure;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Turns down structures on the wrong side of the waterline ({@link ShoreSide}) and mansions on unsuitable ground ({@link MansionFoundation}). */
@Mixin(Structure.class)
abstract class StructureMixin {
	@ModifyReturnValue(method = "findValidGenerationPoint", at = @At("RETURN"))
	private Optional<Structure.GenerationStub> finisterra$checkGround(Optional<Structure.GenerationStub> stub,
			@Local(argsOnly = true) Structure.GenerationContext context) {
		if (stub.isEmpty() || !(context.biomeSource() instanceof FiniteBiomeSource source)) {
			return stub;
		}
		if (!ShoreSide.fits(stub.get(), context)) {
			return Optional.empty();
		}
		return source.needsLowFoundation((Structure) (Object) this) ? MansionFoundation.onFittingGround(stub.get(), context) : stub;
	}
}

package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.structure.MansionFoundation;

import java.util.Optional;

import net.minecraft.world.level.levelgen.structure.Structure;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Turns down woodland mansions (and the structures of their set) on steep ground or sunk into a slope, see {@link MansionFoundation}. */
@Mixin(Structure.class)
abstract class StructureMixin {
	@ModifyReturnValue(method = "findValidGenerationPoint", at = @At("RETURN"))
	private Optional<Structure.GenerationStub> finisterra$avoidHighFoundations(Optional<Structure.GenerationStub> stub,
			@Local(argsOnly = true) Structure.GenerationContext context) {
		if (stub.isEmpty() || !(context.biomeSource() instanceof FiniteBiomeSource source) || !source.needsLowFoundation((Structure) (Object) this)) {
			return stub;
		}
		return MansionFoundation.onFittingGround(stub.get(), context);
	}
}

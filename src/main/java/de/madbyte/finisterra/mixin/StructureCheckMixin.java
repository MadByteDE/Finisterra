package de.madbyte.finisterra.mixin;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.SeamFilter;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Structure searches ({@code /locate}, maps, dolphins) skip starts near the seam, like {@link ChunkGeneratorMixin} does. */
@Mixin(StructureCheck.class)
abstract class StructureCheckMixin {
	@Shadow
	@Final
	private ChunkGenerator chunkGenerator;

	@Inject(method = "canCreateStructure", at = @At("HEAD"), cancellable = true)
	private void finisterra$noStartsNearTheSeam(ChunkPos pos, Structure structure, CallbackInfoReturnable<Boolean> cir) {
		FiniteBiomeSource.settingsOf(chunkGenerator)
				.filter(settings -> !SeamFilter.allowsStructureStart(settings, pos.getMiddleBlockX(), pos.getMiddleBlockZ()))
				.ifPresent(settings -> cir.setReturnValue(false));
	}
}

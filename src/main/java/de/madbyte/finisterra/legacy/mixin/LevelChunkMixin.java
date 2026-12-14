package de.madbyte.finisterra.legacy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.legacy.EnclosedFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves out the water ticks of a fresh chunk that would change nothing, see {@link EnclosedFluids}. */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	@WrapOperation(
			method = "postProcessGeneration",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V")
	)
	private void finisterra$skipEnclosedSources(FluidState fluid, Level level, BlockPos pos, Operation<Void> original) {
		if (!(level instanceof ServerLevel serverLevel) || !EnclosedFluids.skipsTick(serverLevel, pos, fluid)) {
			original.call(fluid, level, pos);
		}
	}
}

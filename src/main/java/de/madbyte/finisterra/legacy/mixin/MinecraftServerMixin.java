package de.madbyte.finisterra.legacy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.worldgen.CoastalOrigin;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The spawn on a beach on 1.21.1, which has no {@code getOrigin}: replaces vanilla's search for the spawn chunk. */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
	@WrapOperation(
			method = "setInitialSpawn",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Climate$Sampler;findSpawnPosition()Lnet/minecraft/core/BlockPos;")
	)
	private static BlockPos finisterra$spawnAtTheCoast(Climate.Sampler sampler, Operation<BlockPos> original, @Local(argsOnly = true) ServerLevel level) {
		if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator) {
			Optional<ChunkPos> origin = CoastalOrigin.find(generator, level.getChunkSource().randomState(), level.getSeed());
			if (origin.isPresent()) {
				return origin.get().getWorldPosition();
			}
		}
		return original.call(sampler);
	}
}

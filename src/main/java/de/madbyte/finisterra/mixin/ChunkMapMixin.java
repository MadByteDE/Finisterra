package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.TerrainSettingsAccess;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The world's random state compiles the finite noise settings, like the terrain. */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
	@WrapOperation(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;generatorSettings()Lnet/minecraft/core/Holder;")
	)
	private Holder<NoiseGeneratorSettings> finisterra$useTerrainSettings(NoiseBasedChunkGenerator generator,
			Operation<Holder<NoiseGeneratorSettings>> original) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource
				? ((TerrainSettingsAccess) (Object) generator).finisterra$terrainSettings()
				: original.call(generator);
	}
}

package de.madbyte.finisterra.mixin;

//? if >26.3 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.worldgen.TerrainSettingsAccess;

import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
//?}
import net.minecraft.world.level.levelgen.RandomState;

import org.spongepowered.asm.mixin.Mixin;
//? if >26.3
import org.spongepowered.asm.mixin.injection.At;

/** The world's random state compiles the finite noise settings, like the terrain (up to 26.3: {@code ChunkMapMixin}). */
@Mixin(RandomState.class)
abstract class RandomStateMixin {
	//? if >26.3 {
	@WrapOperation(
			method = "createForGenerator",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;generatorSettings()Lnet/minecraft/core/Holder;")
	)
	private static Holder<NoiseGeneratorSettings> finisterra$useTerrainSettings(NoiseBasedChunkGenerator generator,
			Operation<Holder<NoiseGeneratorSettings>> original) {
		return ((TerrainSettingsAccess) (Object) generator).finisterra$terrainSettings();
	}
	//?}
}

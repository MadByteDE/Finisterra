package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.IcebergLimitAccess;
import de.madbyte.finisterra.worldgen.TerrainSettingsAccess;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteeAccess;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteeContext;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The world's random state compiles the finite noise settings, like the terrain, and its surface system learns the world bounds (icebergs). */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
	@Shadow
	@Final
	private RandomState randomState;

	@Shadow
	@Final
	private WorldGenContext worldGenContext;

	@Shadow
	@Final
	private ServerLevel level;

	@Shadow
	@Final
	private ChunkGeneratorStructureState chunkGeneratorState;

	// The structure state knows neither the level nor the structure templates, but checking a structure start needs both.
	@Inject(method = "<init>", at = @At("TAIL"))
	private void finisterra$guaranteeStructures(CallbackInfo ci, @Local(argsOnly = true) StructureTemplateManager structureManager) {
		FiniteBiomeSource.settingsOf(worldGenContext.generator())
				.filter(settings -> settings.guaranteeStructures() && VersionCompat.generatesStructures(level.getServer()))
				.ifPresent(settings -> ((StructureGuaranteeAccess) chunkGeneratorState).finisterra$guaranteeStructures(
						new StructureGuaranteeContext(level.registryAccess(), worldGenContext.generator(), structureManager, level)));
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void finisterra$limitIcebergs(CallbackInfo ci) {
		FiniteBiomeSource.settingsOf(worldGenContext.generator())
				.ifPresent(settings -> ((IcebergLimitAccess) randomState.surfaceSystem()).finisterra$limitIcebergs(settings));
	}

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

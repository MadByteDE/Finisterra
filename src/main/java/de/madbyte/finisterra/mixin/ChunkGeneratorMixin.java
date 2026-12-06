package de.madbyte.finisterra.mixin;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.SeamFilter;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

//? if >=26.1 {
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
//?}
//? if >26.3 {
import java.util.concurrent.CompletableFuture;

import net.minecraft.core.HolderGetter;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import net.minecraft.core.RegistryAccess;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Skips structure starts within 128 blocks of the wrap seam, where their pieces would be cut off at the edge (see {@link SeamFilter}). */
@Mixin(ChunkGenerator.class)
abstract class ChunkGeneratorMixin {
	//? if >26.3 {
	@Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
	private void finisterra$skipStructuresNearSeam(HolderGetter.Provider registryAccess, ChunkGeneratorStructureState state,
			StructureManager structureManager, ChunkAccess centerChunk, StructureTemplateManager structureTemplateManager, ResourceKey<Level> level,
			CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
		if (finisterra$nearSeam(centerChunk)) {
			cir.setReturnValue(CompletableFuture.completedFuture(centerChunk));
		}
	}
	//?} else if >=26.1 {
	/*@Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
	private void finisterra$skipStructuresNearSeam(RegistryAccess registryAccess, ChunkGeneratorStructureState state,
			StructureManager structureManager, ChunkAccess centerChunk, StructureTemplateManager structureTemplateManager, ResourceKey<Level> level,
			CallbackInfo ci) {
		if (finisterra$nearSeam(centerChunk)) {
			ci.cancel();
		}
	}
	*///?} else {
	/*@Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
	private void finisterra$skipStructuresNearSeam(RegistryAccess registryAccess, ChunkGeneratorStructureState state,
			StructureManager structureManager, ChunkAccess centerChunk, StructureTemplateManager structureTemplateManager, CallbackInfo ci) {
		if (finisterra$nearSeam(centerChunk)) {
			ci.cancel();
		}
	}
	*///?}

	@Unique
	private boolean finisterra$nearSeam(ChunkAccess chunk) {
		ChunkPos pos = chunk.getPos();
		return FiniteBiomeSource.settingsOf((ChunkGenerator) (Object) this)
				.filter(settings -> !SeamFilter.allowsStructureStart(settings, pos.getMiddleBlockX(), pos.getMiddleBlockZ()))
				.isPresent();
	}
}

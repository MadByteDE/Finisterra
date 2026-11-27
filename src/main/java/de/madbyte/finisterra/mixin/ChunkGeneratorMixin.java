package de.madbyte.finisterra.mixin;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.SeamFilter;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.1 {
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
//?}

/** Skips structure starts within 128 blocks of the wrap seam, where their pieces would be cut off at the edge (see {@link SeamFilter}). */
@Mixin(ChunkGenerator.class)
abstract class ChunkGeneratorMixin {
	@Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
	private void finisterra$skipStructuresNearSeam(
			RegistryAccess registryAccess,
			ChunkGeneratorStructureState state,
			StructureManager structureManager,
			ChunkAccess centerChunk,
			StructureTemplateManager structureTemplateManager,
			//? if >=26.1
			ResourceKey<Level> level,
			CallbackInfo ci
	) {
		ChunkPos pos = centerChunk.getPos();
		FiniteBiomeSource.settingsOf((ChunkGenerator) (Object) this)
				.filter(settings -> !SeamFilter.allowsStructureStart(settings, pos.getMiddleBlockX(), pos.getMiddleBlockZ()))
				.ifPresent(settings -> ci.cancel());
	}
}

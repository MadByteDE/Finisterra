package de.madbyte.finisterra.mixin;

import de.madbyte.finisterra.world.WorldBounds;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.StrongholdRings;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives concentric ring sets (strongholds) a single start inside the world, see {@link StrongholdRings}. */
@Mixin(ChunkGeneratorStructureState.class)
abstract class ChunkGeneratorStructureStateMixin {
	@Shadow
	@Final
	private BiomeSource biomeSource;

	@Shadow
	@Final
	private long concentricRingsSeed;

	@Inject(method = "generateRingPositions", at = @At("HEAD"), cancellable = true)
	private void finisterra$replaceRingStarts(Holder<StructureSet> structureSet, ConcentricRingsStructurePlacement placement,
			CallbackInfoReturnable<CompletableFuture<List<ChunkPos>>> cir) {
		if (biomeSource instanceof FiniteBiomeSource source && placement.count() > 0) {
			long seed = concentricRingsSeed ^ structureSet.unwrapKey().map(key -> (long) key.identifier().hashCode()).orElse(0L);
			WorldBounds bounds = new WorldBounds(source.settings().worldBlocks());
			cir.setReturnValue(CompletableFuture.completedFuture(List.of(StrongholdRings.singleStart(bounds, seed))));
		}
	}
}

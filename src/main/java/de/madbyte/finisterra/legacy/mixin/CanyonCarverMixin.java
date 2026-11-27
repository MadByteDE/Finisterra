package de.madbyte.finisterra.legacy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.SubsurfaceCanyons;

import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Canyons on the island start low, see {@link SubsurfaceCanyons}; 1.21.1's counterpart of the wrap in {@code NoiseBasedChunkGeneratorMixin}. */
@Mixin(NoiseBasedChunkGenerator.class)
abstract class CanyonCarverMixin {
	@WrapOperation(
			method = "applyCarvers",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/carver/ConfiguredWorldCarver;carve(Lnet/minecraft/world/level/levelgen/carver/CarvingContext;Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/function/Function;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/Aquifer;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/CarvingMask;)Z")
	)
	private boolean finisterra$keepCanyonsBelowTheSurface(ConfiguredWorldCarver<?> carver, CarvingContext context, ChunkAccess chunk,
			Function<BlockPos, Holder<Biome>> biomes, RandomSource random, Aquifer aquifer, ChunkPos sourcePos, CarvingMask mask,
			Operation<Boolean> original) {
		boolean finite = ((ChunkGenerator) (Object) this).getBiomeSource() instanceof FiniteBiomeSource;
		return original.call(finite ? SubsurfaceCanyons.limit(carver) : carver, context, chunk, biomes, random, aquifer, sourcePos, mask);
	}
}

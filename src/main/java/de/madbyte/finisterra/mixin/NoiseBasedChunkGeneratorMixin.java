package de.madbyte.finisterra.mixin;

import com.google.common.base.Suppliers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
//? if >=26.1 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//?}

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.FiniteNoiseSettings;
import de.madbyte.finisterra.worldgen.TerrainSettingsAccess;
//? if >=26.1 {
import de.madbyte.finisterra.worldgen.CoastalOrigin;
import de.madbyte.finisterra.worldgen.SubsurfaceCanyons;
//?}

import java.util.function.Supplier;
//? if >=26.1
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
//? if >=26.1 {
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.CarverOutput;
import net.minecraft.world.level.levelgen.RandomState;
//? if >26.3 {
import net.minecraft.world.level.levelgen.VerticalAnchor;
//?} else {
/*import net.minecraft.world.level.levelgen.WorldGenerationContext;
*///?}
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
//?}

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >=26.1
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the finite noise settings to terrain generation; {@code generatorSettings()} and the codec keep the stored ones. */
@Mixin(NoiseBasedChunkGenerator.class)
abstract class NoiseBasedChunkGeneratorMixin implements TerrainSettingsAccess {
	@Shadow
	@Final
	private Holder<NoiseGeneratorSettings> settings;

	@Unique
	private @Nullable Supplier<Holder<NoiseGeneratorSettings>> finisterra$finiteSettings;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void finisterra$prepareFiniteSettings(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> vanillaSettings, CallbackInfo ci) {
		if (biomeSource instanceof FiniteBiomeSource finiteSource) {
			// Lazy: the settings reference may not be bound yet while the world preset is decoded.
			finisterra$finiteSettings = Suppliers.memoize(() -> Holder.direct(FiniteNoiseSettings.apply(vanillaSettings.value(), finiteSource.layouts(),
					finiteSource.settings().worldgenVersion())));
		}
	}

	@Override
	public Holder<NoiseGeneratorSettings> finisterra$terrainSettings() {
		return finisterra$finiteSettings != null ? finisterra$finiteSettings.get() : settings;
	}

	// Every read whose result depends on density functions; the other reads are the same for both settings. require counts
	// the reads in all listed methods together, so a method that drops its read fails at load.
	//? if >26.3 {
	@ModifyExpressionValue(
			// The private buildTerrain reads the climate sampler and the material rule; the public overload only the noise settings.
			// addDebugScreenInfo shows the settings' debug functions on F3.
			method = {"createNoiseChunk", "getOrigin", "addDebugScreenInfo",
					"buildTerrain(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/server/level/WorldGenRegion;Ljava/util/Set;Lnet/minecraft/world/level/levelgen/NoiseSettings;)Lnet/minecraft/world/level/chunk/ChunkAccess;"},
			require = 5,
	//?} else if >=26.1 {
	/*@ModifyExpressionValue(
			method = {"createNoiseChunk", "iterateNoiseColumn", "doFill", "debugPreliminarySurfaceLevel", "getOrigin", "addDebugScreenInfo"},
			require = 10,
	*///?} else {
	/*// 1.21.1 also builds the surface and the carvers from the settings; buildSurface is overloaded, so it needs its descriptor.
	@ModifyExpressionValue(
			method = {"createNoiseChunk", "iterateNoiseColumn", "doFill", "applyCarvers",
					"buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/blending/Blender;)V"},
			require = 7,
	*///?}
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;settings:Lnet/minecraft/core/Holder;")
	)
	private Holder<NoiseGeneratorSettings> finisterra$useFiniteSettings(Holder<NoiseGeneratorSettings> original) {
		return finisterra$terrainSettings();
	}

	//? if >=26.1 {
	/** Canyons on the island start low, see {@link SubsurfaceCanyons}; 1.21.1 has {@code CanyonCarverMixin}. */
	//? if >26.3 {
	@WrapOperation(
			method = "generateCarvingMask",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/carver/WorldCarver;carve(Lnet/minecraft/world/level/levelgen/VerticalAnchor$Context;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/CarverOutput;)Z")
	)
	private boolean finisterra$keepCanyonsBelowTheSurface(WorldCarver carver, VerticalAnchor.Context context, RandomSource random, ChunkPos chunkPos,
			ChunkPos sourcePos, CarverOutput output, Operation<Boolean> original) {
	//?} else {
	/*@WrapOperation(
			method = "generateCarvers",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/carver/WorldCarver;carve(Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/CarverOutput;)Z")
	)
	private boolean finisterra$keepCanyonsBelowTheSurface(WorldCarver carver, WorldGenerationContext context, RandomSource random, ChunkPos chunkPos,
			ChunkPos sourcePos, CarverOutput output, Operation<Boolean> original) {
	*///?}
		WorldCarver used = finisterra$finiteSettings != null && carver instanceof CanyonWorldCarver canyon ? SubsurfaceCanyons.limit(canyon) : carver;
		return original.call(used, context, random, chunkPos, sourcePos, output);
	}

	@Unique
	private @Nullable RandomState finisterra$coastalOriginState;

	@Unique
	private @Nullable Optional<ChunkPos> finisterra$coastalOrigin;

	/**
	 * Moves the spawn to a beach (see {@link CoastalOrigin}) before vanilla's own spawn search runs; without a beach, or
	 * switched off in the settings, vanilla's result stays, near the middle of the island. Vanilla asks twice when the world
	 * is created (spawn and structure state), so the coastal spot is kept per random state. 1.21.1 has
	 * {@code MinecraftServerMixin}.
	 */
	@Inject(method = "getOrigin", at = @At("HEAD"), cancellable = true)
	private void finisterra$spawnAtTheCoast(RandomState randomState, CallbackInfoReturnable<ChunkPos> cir) {
		if (finisterra$finiteSettings == null) {
			return;
		}
		if (finisterra$coastalOriginState != randomState || finisterra$coastalOrigin == null) {
			finisterra$coastalOrigin = CoastalOrigin.find((NoiseBasedChunkGenerator) (Object) this, randomState, randomState.seed());
			finisterra$coastalOriginState = randomState;
		}
		finisterra$coastalOrigin.ifPresent(cir::setReturnValue);
	}
	//?}
}

package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import java.util.Optional;

import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Chunksmith's pre-generation on entering a world covers the finite world plus 8 chunks instead of a large circle of ocean. */
@Pseudo
@Mixin(targets = "com.kishku7.chunksmith.worldenter.WorldEnterPregen", remap = false)
abstract class ChunksmithWorldEnterMixin {
	@Unique
	private static final int FINISTERRA$OCEAN_BEYOND_EDGE_BLOCKS = 8 * 16;

	@ModifyExpressionValue(method = "onServerStarted", require = 0,
			at = @At(value = "INVOKE", target = "Lcom/kishku7/chunksmith/platform/Config;getWorldEnterPregenRadius()J"))
	private static long finisterra$coverTheWorld(long radius, @Local(argsOnly = true) MinecraftServer server) {
		return finisterra$settings(server).map(settings -> (long) settings.worldBlocks() / 2 + FINISTERRA$OCEAN_BEYOND_EDGE_BLOCKS).orElse(radius);
	}

	@ModifyExpressionValue(method = "onServerStarted", require = 0,
			at = @At(value = "INVOKE", target = "Lcom/kishku7/chunksmith/platform/Config;getWorldEnterPregenShape()Ljava/lang/String;"))
	private static String finisterra$squareLikeTheWorld(String shape, @Local(argsOnly = true) MinecraftServer server) {
		return finisterra$settings(server).isPresent() ? "square" : shape;
	}

	// The world is centered on 0, 0; the spawn lies on a beach near the coast.
	@ModifyExpressionValue(method = "resolveCenter", require = 0,
			at = @At(value = "INVOKE", target = "Lcom/kishku7/chunksmith/platform/Config;getWorldEnterPregenCenter()Ljava/lang/String;"))
	private static String finisterra$centerOfTheWorld(String center, @Local(argsOnly = true) MinecraftServer server) {
		return finisterra$settings(server).isPresent() ? "origin" : center;
	}

	@Unique
	private static Optional<FiniteWorldSettings> finisterra$settings(MinecraftServer server) {
		return FiniteBiomeSource.settingsOf(server.overworld().getChunkSource().getGenerator());
	}
}

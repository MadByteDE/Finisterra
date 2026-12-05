package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import de.madbyte.finisterra.compat.BiomeMods;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryDataLoader;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=26.1
import java.util.concurrent.CompletableFuture;

/** Hands the loaded worldgen registries to the biome mods that need them, before any biome source is decoded with them. */
@Mixin(RegistryDataLoader.class)
abstract class RegistryDataLoaderMixin {
	//? if >=26.1 {
	@ModifyReturnValue(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Ljava/util/List;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"))
	private static CompletableFuture<RegistryAccess.Frozen> finisterra$useRegistries(CompletableFuture<RegistryAccess.Frozen> loaded) {
		return loaded.thenApply(BiomeMods::useRegistries);
	}
	//?} else {
	/*@ModifyReturnValue(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)Lnet/minecraft/core/RegistryAccess$Frozen;", at = @At("RETURN"))
	private static RegistryAccess.Frozen finisterra$useRegistries(RegistryAccess.Frozen loaded) {
		return BiomeMods.useRegistries(loaded);
	}
	*///?}
}

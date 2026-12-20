package de.madbyte.finisterra.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.worldgen.FiniteWorldPreset;

import java.util.Optional;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * "Re-Create" keeps the finite preset with its settings; vanilla finds the preset by the generator and would take "Default".
 * Biome mods installed since then join the new world, as vanilla adds their data packs.
 */
@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin {
	@WrapOperation(
			method = "createFromExisting",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/presets/WorldPresets;fromSettings(Lnet/minecraft/world/level/levelgen/WorldDimensions;)Ljava/util/Optional;")
	)
	private static Optional<ResourceKey<WorldPreset>> finisterra$keepFinitePreset(WorldDimensions dimensions,
			Operation<Optional<ResourceKey<WorldPreset>>> original) {
		return FiniteWorldPreset.biomeSourceOf(dimensions).isPresent() ? Optional.of(FiniteWorldPreset.KEY) : original.call(dimensions);
	}

	@ModifyReturnValue(method = "createFromExisting", at = @At("RETURN"))
	private static CreateWorldScreen finisterra$installedBiomeMods(CreateWorldScreen screen) {
		if (FiniteWorldPreset.biomeSourceOf(screen.getUiState().getSettings().selectedDimensions()).isPresent()) {
			screen.getUiState().updateDimensions((registries, dimensions) -> FiniteWorldPreset.withInstalledBiomeMods(dimensions, registries));
		}
		return screen;
	}
}

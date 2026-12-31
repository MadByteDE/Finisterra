package de.madbyte.finisterra.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.client.FiniteWorldPresetEditor;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.config.ServerConfig;
import de.madbyte.finisterra.worldgen.BiomeCatalogs;
import de.madbyte.finisterra.worldgen.FiniteWorldPreset;

import java.util.Map;
import java.util.Optional;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the finite preset's editor to vanilla's immutable editor map, which enables "Customize" for it, and starts a new finite
 * world with the settings of {@code config/finisterra/settings.json}.
 */
@Mixin(WorldCreationUiState.class)
abstract class WorldCreationUiStateMixin {
	@WrapOperation(
			method = {"getPresetEditor", "updatePresetLists"},
			at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;")
			//? if <26.1 {
			/*// NeoForge 1.21.1 looks the editor up through a method reference; FinisterraNeoForgeClient registers it there.
			, require = 0
			*///?}
	)
	private Object finisterra$addFinitePresetEditor(Map<?, ?> editors, Object presetKey, Operation<Object> original) {
		Object editor = original.call(editors, presetKey);
		if (editor == null && Optional.of(FiniteWorldPreset.KEY).equals(presetKey) && FiniteWorldPresetEditor.available()) {
			return FiniteWorldPresetEditor.INSTANCE;
		}
		return editor;
	}

	/** Choosing the preset recreates its dimensions with the default settings; "Re-Create" and data pack changes keep theirs. */
	@Inject(method = "setWorldType", at = @At("TAIL"))
	private void finisterra$startWithConfig(WorldCreationUiState.WorldTypeEntry worldType, CallbackInfo ci) {
		Holder<WorldPreset> preset = worldType.preset();
		if (preset != null && preset.is(FiniteWorldPreset.KEY) && ServerConfig.exists()) {
			((WorldCreationUiState) (Object) this).updateDimensions((registries, dimensions) -> FiniteWorldPreset.withSettings(dimensions, registries,
					source -> ServerConfig.loadIfPresent(Profiles.resolver(registries, source.regions()::biomeIds,
							() -> BiomeCatalogs.modClimates(source.regions())))
							.orElse(source.settings())));
		}
	}
}

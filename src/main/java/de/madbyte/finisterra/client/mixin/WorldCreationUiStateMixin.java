package de.madbyte.finisterra.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.client.FiniteWorldPresetEditor;
import de.madbyte.finisterra.worldgen.FiniteWorldPreset;

import java.util.Map;
import java.util.Optional;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Adds the finite preset's editor to vanilla's immutable editor map, which enables "Customize" for it. */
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
}

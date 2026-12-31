package de.madbyte.finisterra.client.mixin;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the seed field follow the seed the island preview rolls; vanilla fills it only when it builds the tab. */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
abstract class WorldTabMixin {
	@Shadow
	@Final
	private EditBox seedEdit;

	@Inject(method = "<init>", at = @At("TAIL"), require = 0)
	private void finisterra$followSeed(CreateWorldScreen screen, CallbackInfo ci) {
		screen.getUiState().addListener(state -> {
			if (!seedEdit.getValue().equals(state.getSeed())) {
				seedEdit.setValue(state.getSeed());
			}
		});
	}
}

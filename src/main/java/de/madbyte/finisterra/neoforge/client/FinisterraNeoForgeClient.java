package de.madbyte.finisterra.neoforge.client;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.client.FiniteWorldPresetEditor;
import de.madbyte.finisterra.worldgen.FiniteWorldPreset;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
//? if >=26.4 {
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries;
import net.neoforged.neoforge.registries.DeferredRegister;
//?} else {
/*import net.neoforged.neoforge.client.event.RegisterPresetEditorsEvent;
*///?}

/**
 * NeoForge's client entry point. NeoForge takes the editor behind "Customize" from a registry (26.3 and older: an event)
 * of its own, so it is registered here; {@code WorldCreationUiStateMixin} covers the check whether a preset can be customized.
 */
@Mod(value = Finisterra.MOD_ID, dist = Dist.CLIENT)
public final class FinisterraNeoForgeClient {
	public FinisterraNeoForgeClient(IEventBus modBus) {
		if (FiniteWorldPresetEditor.available()) {
			//? if >=26.4 {
			DeferredRegister<PresetEditor> editors = DeferredRegister.create(NeoForgeClientRegistries.Keys.WORLD_PRESET_EDITOR, Finisterra.MOD_ID);
			editors.register(FiniteWorldPreset.KEY.identifier().getPath(), () -> FiniteWorldPresetEditor.INSTANCE);
			editors.register(modBus);
			//?} else {
			/*modBus.addListener((RegisterPresetEditorsEvent event) -> event.register(FiniteWorldPreset.KEY, FiniteWorldPresetEditor.INSTANCE));
			*///?}
		}
	}
}

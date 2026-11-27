package de.madbyte.finisterra.neoforge.client;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.client.FiniteWorldPresetEditor;
import de.madbyte.finisterra.worldgen.FiniteWorldPreset;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterPresetEditorsEvent;

/**
 * NeoForge's client entry point. NeoForge takes the editor behind "Customize" from a map of its own, so it is registered
 * here; {@code WorldCreationUiStateMixin} covers the check whether a preset can be customized.
 */
@Mod(value = Finisterra.MOD_ID, dist = Dist.CLIENT)
public final class FinisterraNeoForgeClient {
	public FinisterraNeoForgeClient(IEventBus modBus) {
		if (FiniteWorldPresetEditor.available()) {
			modBus.addListener((RegisterPresetEditorsEvent event) -> event.register(FiniteWorldPreset.KEY, FiniteWorldPresetEditor.INSTANCE));
		}
	}
}

package de.madbyte.finisterra.client;

import de.madbyte.finisterra.client.screen.SettingsScreen;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.FiniteWorldPreset;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.core.registries.Registries;

/** "Customize" for the finite preset: the settings screen, which writes its settings into the world being created. */
public final class FiniteWorldPresetEditor implements PresetEditor {
	public static final PresetEditor INSTANCE = new FiniteWorldPresetEditor();
	private static final String YACL = "yet_another_config_lib_v3";

	private FiniteWorldPresetEditor() {
	}

	/** The screen needs YACL; without it, "Customize" stays greyed out and the defaults apply. */
	public static boolean available() {
		return Platform.INSTANCE.isModLoaded(YACL);
	}

	@Override
	public Screen createEditScreen(CreateWorldScreen parent, WorldCreationContext context) {
		FiniteBiomeSource source = FiniteWorldPreset.biomeSourceOf(context.selectedDimensions()).orElseThrow();
		List<String> guaranteedStructures = context.worldgenLoadContext().lookupOrThrow(Registries.STRUCTURE_SET)
				.get(StructureGuaranteePlanner.GUARANTEED)
				.map(tag -> tag.stream().flatMap(set -> set.unwrapKey().stream()).map(key -> key.identifier().toString()).toList())
				.orElse(List.of());
		Consumer<FiniteWorldSettings> onSave = settings -> parent.getUiState()
				.updateDimensions((registries, dimensions) -> FiniteWorldPreset.withSettings(dimensions, registries, old -> settings));
		// A new world's margin follows the render distance from the first opening on, also if the screen is left without saving.
		FiniteWorldSettings settings = source.settings();
		if (settings.oceanMarginChunks() == FiniteWorldSettings.DEFAULT.oceanMarginChunks()
				&& settings.oceanMarginChunks() != SettingsScreen.defaultMarginChunks()) {
			settings = settings.withOceanMarginChunks(SettingsScreen.defaultMarginChunks());
			onSave.accept(settings);
		}
		return SettingsScreen.create(parent, settings, source.biomeCatalog(), guaranteedStructures, onSave);
	}
}

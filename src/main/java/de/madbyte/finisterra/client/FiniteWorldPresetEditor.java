package de.madbyte.finisterra.client;

import de.madbyte.finisterra.client.screen.IslandPreview;
import de.madbyte.finisterra.client.screen.ProfileChoice;
import de.madbyte.finisterra.client.screen.SettingsScreen;
import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InstalledBiomes;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.config.ServerConfig;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.BiomeCatalogs;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.FiniteWorldPreset;
import de.madbyte.finisterra.worldgen.PreviewWorld;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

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
		BiomeCatalog catalog = BiomeCatalogs.of(source.regions());
		HolderLookup.Provider registries = context.worldgenLoadContext();
		FiniteWorldSettings start = ServerConfig.loadIfPresent(Profiles.resolver(registries, catalog::biomes, catalog::modClimates))
				.orElse(FiniteWorldSettings.DEFAULT);
		InstalledBiomes installed = Profiles.installed(registries, catalog.biomes(), catalog.modClimates());
		ProfileChoice profiles = new ProfileChoice(start, Profiles.all(registries), (entry, base) -> entry.profile().apply(base, installed, entry.id()));
		IslandPreview.Seed seed = new IslandPreview.Seed(parent.getUiState()::getSeed, parent.getUiState()::setSeed);
		NoiseGeneratorSettings vanilla = ((NoiseBasedChunkGenerator) context.selectedDimensions().overworld()).generatorSettings().value();
		PreviewWorld world = new PreviewWorld(source, vanilla, registries);
		return SettingsScreen.create(parent, source.settings(), catalog, guaranteedStructures, profiles, seed, world, onSave);
	}
}

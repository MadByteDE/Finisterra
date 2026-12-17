package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;
import static de.madbyte.finisterra.client.screen.ScreenOptions.enumOption;
import static de.madbyte.finisterra.client.screen.ScreenOptions.option;

import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.config.RockFrequency;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.config.ServerConfig;

import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.ControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.gui.controllers.LabelController;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/**
 * The settings screen of a finite world, built with YACL: tabs for the world, the biomes, their weighting, the structures
 * and the mod itself. The options edit a draft, which YACL's save button hands to the world being created.
 */
public final class SettingsScreen {
	private static final long EXPORT_RESULT_MILLIS = 3000;
	/** The leftmost position of the cell size slider stands for automatic. */
	private static final int AUTOMATIC_CELL_SIZE = FiniteWorldSettings.MIN_BIOME_CELL_CHUNKS - 1;
	private static final int ISLAND_SIZE_STEP = 16;
	private static final int ROUNDNESS_STEP = 5;
	private static final int RUGGEDNESS_STEP = 10;

	private final Drafts drafts;
	private final List<String> guaranteedStructures;
	private final BiomeOptions biomes;
	private final ProfileOption profile;
	private final FiniteWorldSettings start;
	/** Options that hold no setting: the profile, the name of a profile to save and the save switches. */
	private final Set<Option<?>> notSettings = new HashSet<>();
	private final String[] profileName = {""};
	private @Nullable YetAnotherConfigLib config;
	private @Nullable Option<Integer> islandSize;
	private @Nullable Option<Integer> cellSize;

	private SettingsScreen(FiniteWorldSettings settings, BiomeCatalog catalog, List<String> guaranteedStructures, ProfileChoice profiles) {
		this.drafts = new Drafts(new SettingsDraft(settings, catalog.biomes(), guaranteedStructures),
				new SettingsDraft(FiniteWorldSettings.DEFAULT, catalog.biomes(), guaranteedStructures));
		this.guaranteedStructures = guaranteedStructures;
		this.biomes = new BiomeOptions(drafts, catalog, this::pendingIslandChunks, this::pendingCellChunks);
		this.start = profiles.start();
		this.profile = new ProfileOption(profiles.entries(), entry -> draftOf(profiles.settingsOf().apply(entry)).toSettings(), this::setOptions,
				biomes.overview());
	}

	public static Screen create(Screen parent, FiniteWorldSettings settings, BiomeCatalog catalog, List<String> guaranteedStructures,
			ProfileChoice profiles, Consumer<FiniteWorldSettings> onSave) {
		SettingsScreen screen = new SettingsScreen(settings, catalog, guaranteedStructures, profiles);
		YetAnotherConfigLib config = YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "title"))
				.category(screen.worldCategory())
				.category(screen.biomes.biomeCategory())
				.category(screen.biomes.weightingCategory())
				.category(screen.structureCategory())
				.category(new AboutTab(Component.translatable(KEY + "category.about")))
				.save(() -> onSave.accept(screen.drafts.saved.toSettings()))
				.build();
		screen.config = config;
		screen.biomes.ready();
		screen.profile.watch(screen.editableOptions().toList(), () -> screen.pendingDraft().toSettings());
		return config.generateScreen(parent);
	}

	private ConfigCategory worldCategory() {
		OptionGroup export = OptionGroup.createBuilder()
				.name(Component.translatable(KEY + "section.save"))
				.option(saveSwitch("export", this::export))
				.option(ButtonOption.createBuilder()
						.name(Component.translatable(KEY + "save_profile.open"))
						.text(Component.empty())
						.description(OptionDescription.of(Component.translatable(KEY + "save_profile.description")))
						.action((screen, button) -> ScreenOptions.show(saveProfileScreen(screen)))
						.build())
				.build();
		Option<String> profileOption = profile.build(drafts.saved.toSettings());
		notSettings.add(profileOption);
		return ConfigCategory.createBuilder()
				.name(Component.translatable(KEY + "category.world"))
				.option(profileOption)
				.group(islandGroup())
				.group(gameplayGroup())
				.group(export)
				.build();
	}

	private OptionGroup islandGroup() {
		SettingsDraft defaults = drafts.defaults;
		islandSize = option("size", defaults.islandChunks, () -> drafts.source.islandChunks, value -> drafts.target.islandChunks = value,
				slider(FiniteWorldSettings.MIN_ISLAND_CHUNKS, FiniteWorldSettings.MAX_ISLAND_CHUNKS, ISLAND_SIZE_STEP,
						value -> Component.translatable(KEY + "chunks_and_blocks", value, value * 16)));
		cellSize = option("biome_cell_size", AUTOMATIC_CELL_SIZE, () -> drafts.source.automaticCellSize() ? AUTOMATIC_CELL_SIZE : drafts.source.biomeCellChunks,
				value -> drafts.target.biomeCellChunks = value == AUTOMATIC_CELL_SIZE ? FiniteWorldSettings.AUTOMATIC : value,
				slider(AUTOMATIC_CELL_SIZE, FiniteWorldSettings.MAX_BIOME_CELL_CHUNKS, 1, this::cellSizeText));
		Option<Integer> margin = option("ocean_margin", defaults.oceanMarginChunks, () -> drafts.source.oceanMarginChunks,
				value -> drafts.target.oceanMarginChunks = value,
				slider(FiniteWorldSettings.MIN_OCEAN_MARGIN_CHUNKS, FiniteWorldSettings.MAX_OCEAN_MARGIN_CHUNKS, 1,
						value -> Component.translatable(KEY + "chunks", value)));
		Option<Integer> roundness = option("island_roundness", defaults.islandRoundness, () -> drafts.source.islandRoundness,
				value -> drafts.target.islandRoundness = value,
				slider(0, FiniteWorldSettings.MAX_ISLAND_ROUNDNESS, ROUNDNESS_STEP, value -> Component.translatable(KEY + "percent", value)));
		Option<Integer> deformation = option("outline_deformation", defaults.outlineDeformation, () -> drafts.source.outlineDeformation,
				value -> drafts.target.outlineDeformation = value,
				slider(0, FiniteWorldSettings.MAX_OUTLINE_DEFORMATION, ROUNDNESS_STEP,
						value -> Component.translatable(KEY + "percent", FiniteWorldSettings.deformationPercent(value))));
		Option<Integer> ruggedness = option("headland_reach", defaults.headlandReach, () -> drafts.source.headlandReach,
				value -> drafts.target.headlandReach = value,
				slider(0, FiniteWorldSettings.MAX_HEADLAND_REACH, RUGGEDNESS_STEP, value -> Component.translatable(KEY + "percent", value)));
		return OptionGroup.createBuilder()
				.name(Component.translatable(KEY + "section.island"))
				.option(islandSize)
				.option(margin)
				.option(roundness)
				.option(deformation)
				.option(ruggedness)
				.option(cellSize)
				.option(enumOption("biome_variety", BiomeVariety.class, defaults.biomeVariety, () -> drafts.source.biomeVariety,
						value -> drafts.target.biomeVariety = value))
				.option(enumOption("climate_layout", ClimateLayout.class, defaults.climateLayout, () -> drafts.source.climateLayout,
						value -> drafts.target.climateLayout = value))
				.option(enumOption("inland_water", InlandWater.class, defaults.inlandWater, () -> drafts.source.inlandWater,
						value -> drafts.target.inlandWater = value))
				.option(steps("mountains", Mountains.values(), defaults.mountains, () -> drafts.source.mountains, value -> drafts.target.mountains = value))
				.option(steps("rock_formations", RockFrequency.values(), defaults.rockFormations, () -> drafts.source.rockFormations,
						value -> drafts.target.rockFormations = value))
				.build();
	}

	private Component cellSizeText(int value) {
		return value == AUTOMATIC_CELL_SIZE
				? Component.translatable(KEY + "biome_cell_size.automatic", pendingCellChunks())
				: Component.translatable(KEY + "chunks", value);
	}

	/** A slider for settings whose values have an order. */
	private static <T extends Enum<T>> Option<Integer> steps(String setting, T[] values, T fallback, Supplier<T> getter, Consumer<T> setter) {
		return option(setting, fallback.ordinal(), () -> getter.get().ordinal(), value -> setter.accept(values[value]),
				slider(0, values.length - 1, 1, value -> ScreenOptions.valueText(setting, values[value])));
	}

	private OptionGroup gameplayGroup() {
		SettingsDraft defaults = drafts.defaults;
		return OptionGroup.createBuilder()
				.name(Component.translatable(KEY + "section.gameplay"))
				.option(option("wrapping", defaults.wrapping, () -> drafts.source.wrapping, value -> drafts.target.wrapping = value, SettingsScreen::onOff))
				.option(option("coastal_spawn", defaults.coastalSpawn, () -> drafts.source.coastalSpawn, value -> drafts.target.coastalSpawn = value,
						SettingsScreen::onOff))
				.build();
	}

	private static Function<Option<Integer>, ControllerBuilder<Integer>> slider(int min, int max, int step, Function<Integer, Component> format) {
		return option -> IntegerSliderControllerBuilder.create(option).range(min, max).step(step).formatValue(format::apply);
	}

	private static ControllerBuilder<Boolean> onOff(Option<Boolean> option) {
		return BooleanControllerBuilder.create(option).onOffFormatter();
	}

	/**
	 * A switch rather than a button, as its text can show the result for a moment. Switched on, it saves and goes back off
	 * at once, so clicking leaves no unsaved change.
	 */
	private Option<Boolean> saveSwitch(String setting, BooleanSupplier save) {
		Component[] result = {Component.empty()};
		long[] resultUntil = {0};
		Option<Boolean> option = Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + setting))
				.description(OptionDescription.of(Component.translatable(KEY + setting + ".description")))
				.binding(false, () -> false, value -> { })
				.addListener((self, event) -> {
					if (event == OptionEventListener.Event.STATE_CHANGE && self.pendingValue()) {
						result[0] = Component.translatable(KEY + (save.getAsBoolean() ? "export.done" : "export.failed"));
						resultUntil[0] = System.currentTimeMillis() + EXPORT_RESULT_MILLIS;
						self.requestSet(false);
					}
				})
				.controller(self -> BooleanControllerBuilder.create(self).formatValue(value -> System.currentTimeMillis() < resultUntil[0]
						? result[0]
						: Component.translatable(KEY + "export.run")))
				.build();
		notSettings.add(option);
		return option;
	}

	/** The binding follows the text, so typing never counts as an unsaved change. */
	private Option<String> profileNameOption() {
		Option<String> option = Option.<String>createBuilder()
				.name(Component.translatable(KEY + "profile_name"))
				.description(OptionDescription.of(Component.translatable(KEY + "profile_name.description")))
				.binding("", () -> profileName[0], value -> profileName[0] = value)
				.controller(StringControllerBuilder::create)
				.addListener((self, event) -> profileName[0] = self.pendingValue())
				.build();
		notSettings.add(option);
		return option;
	}

	/** A screen of its own for the name and the switch, so the world tab keeps one line for it. */
	private Screen saveProfileScreen(Screen parent) {
		return YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "save_profile"))
				.category(ConfigCategory.createBuilder()
						.name(Component.translatable(KEY + "save_profile"))
						.option(profileNameOption())
						.option(saveSwitch("save_profile", this::saveProfile))
						.build())
				.save(() -> {
				})
				.build()
				.generateScreen(parent);
	}

	private boolean saveProfile() {
		SettingsDraft pending = pendingDraft();
		FiniteWorldSettings settings = pending.toSettings();
		Optional<Profiles.Entry> saved = ServerConfig.exportProfile(profileName[0], settings, draftOf(start).toSettings(),
				pending.automaticCellSize());
		saved.ifPresent(entry -> profile.add(entry, settings));
		return saved.isPresent();
	}

	/** The guarantee as a whole, then a switch per set, greyed out while the guarantee is off. */
	private ConfigCategory structureCategory() {
		List<Option<Boolean>> sets = new ArrayList<>();
		for (String set : guaranteedStructures) {
			sets.add(Option.<Boolean>createBuilder()
					.name(Component.literal(set))
					.description(OptionDescription.of(Component.translatable(KEY + "guaranteed_structure.description")))
					.binding(true, () -> !drafts.source.unguaranteedStructures.contains(set), value -> {
						if (value) {
							drafts.target.unguaranteedStructures.remove(set);
						} else {
							drafts.target.unguaranteedStructures.add(set);
						}
					})
					.controller(TickBoxControllerBuilder::create)
					.build());
		}
		Option<Boolean> guarantee = Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + "guarantee_structures"))
				.description(OptionDescription.of(Component.translatable(KEY + "guarantee_structures.description")))
				.binding(drafts.defaults.guaranteeStructures, () -> drafts.source.guaranteeStructures, value -> drafts.target.guaranteeStructures = value)
				.controller(SettingsScreen::onOff)
				.addListener((self, event) -> sets.forEach(option -> option.setAvailable(self.pendingValue())))
				.build();
		OptionGroup.Builder group = OptionGroup.createBuilder().name(Component.translatable(KEY + "section.guaranteed_structures"));
		sets.forEach(group::option);
		return ConfigCategory.createBuilder()
				.name(Component.translatable(KEY + "category.structures"))
				.option(guarantee)
				.group(group.build())
				.build();
	}

	/** Saves the values set so far, saved or not, as the server config. */
	private boolean export() {
		SettingsDraft pending = pendingDraft();
		return ServerConfig.export(pending.toSettings(), pending.automaticCellSize());
	}

	/** A copy of the draft with the values set so far, saved or not. */
	@SuppressWarnings("unchecked")
	private SettingsDraft pendingDraft() {
		SettingsDraft pending = draftOf(drafts.saved.toSettings());
		drafts.target = pending;
		try {
			editableOptions().forEach(option -> ((Option<Object>) option).binding().setValue(option.pendingValue()));
		} finally {
			drafts.target = drafts.saved;
		}
		return pending;
	}

	/** Sets every option to these settings, as unsaved changes. */
	@SuppressWarnings("unchecked")
	private void setOptions(FiniteWorldSettings settings) {
		drafts.source = draftOf(settings);
		try {
			editableOptions().forEach(option -> ((Option<Object>) option).requestSet(option.binding().getValue()));
		} finally {
			drafts.source = drafts.saved;
		}
	}

	/** The options that hold a setting: not those in {@link #notSettings}, buttons or labels. */
	private Stream<Option<?>> editableOptions() {
		return config.categories().stream()
				.flatMap(category -> category.groups().stream())
				.<Option<?>>flatMap(group -> group.options().stream())
				.filter(option -> !notSettings.contains(option))
				.filter(option -> !(option instanceof ButtonOption) && !(option.controller() instanceof LabelController));
	}

	private SettingsDraft draftOf(FiniteWorldSettings settings) {
		return new SettingsDraft(settings, drafts.saved.biomeRules.keySet(), guaranteedStructures);
	}

	private int pendingIslandChunks() {
		return islandSize != null ? islandSize.pendingValue() : drafts.saved.islandChunks;
	}

	private int pendingCellChunks() {
		int value = cellSize != null ? cellSize.pendingValue() : drafts.saved.biomeCellChunks;
		return value == AUTOMATIC_CELL_SIZE || value == FiniteWorldSettings.AUTOMATIC
				? FiniteWorldSettings.automaticBiomeCellChunks(pendingIslandChunks())
				: value;
	}
}

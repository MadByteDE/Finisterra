package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import com.mojang.blaze3d.platform.InputConstants;

import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.config.RockFrequency;
import de.madbyte.finisterra.config.ServerConfig;
import de.madbyte.finisterra.worldgen.PreviewWorld;

import dev.isxander.yacl3.api.Binding;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.ControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.isxander.yacl3.gui.controllers.LabelController;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import net.minecraft.client.gui.screens.Screen;
//? if >=26.1
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/**
 * The settings screen of a finite world, built with YACL: tabs for the world, the biomes, the structures
 * and the mod itself. The options edit a draft, which YACL's save button hands to the world being created.
 */
public final class SettingsScreen {
	private static final long EXPORT_RESULT_MILLIS = 3000;
	/** The leftmost position of the cell size slider stands for automatic. */
	private static final int AUTOMATIC_CELL_SIZE = FiniteWorldSettings.MIN_BIOME_CELL_CHUNKS - 1;
	private static final int ISLAND_SIZE_STEP = 16;
	private static final int PERCENT_STEP = 5;
	private static final int RUGGEDNESS_STEP = 10;

	private final Drafts drafts;
	private final List<String> guaranteedStructures;
	private final BiomeOptions biomes;
	private final ProfileOption profile;
	private final IslandPreview preview;
	private final FiniteWorldSettings start;
	/** Options that hold no setting: the profile, the name of a profile to save and the save switches. */
	private final Set<Option<?>> notSettings = new HashSet<>();
	private final String[] profileName = {""};
	private @Nullable YetAnotherConfigLib config;
	private @Nullable Option<Integer> islandSize;
	private @Nullable Option<Integer> cellSize;

	private SettingsScreen(FiniteWorldSettings settings, BiomeCatalog catalog, List<String> guaranteedStructures, ProfileChoice profiles,
			IslandPreview.Seed seed, PreviewWorld world) {
		this.drafts = new Drafts(new SettingsDraft(settings, catalog.biomes(), guaranteedStructures),
				new SettingsDraft(FiniteWorldSettings.DEFAULT, catalog.biomes(), guaranteedStructures));
		this.guaranteedStructures = guaranteedStructures;
		this.preview = new IslandPreview(() -> pendingDraft().toSettings(), seed, world, biome -> BiomeLook.hoverLines(world.registries(), biome, catalog));
		this.biomes = new BiomeOptions(drafts, catalog, this::pendingIslandChunks, this::pendingCellChunks, preview,
				biome -> BiomeLook.of(world.registries(), biome, catalog.kind(biome)));
		this.start = profiles.start();
		this.profile = new ProfileOption(profiles.entries(), draftOf(start).toSettings(),
				entry -> draftOf(profiles.applyTo().apply(entry, start)).toSettings(),
				(entry, before) -> draftOf(profiles.applyTo().apply(entry, changedStart(before))).toSettings(), this::setOptions, preview);
	}

	/**
	 * @param seed  the seed of the world being created, which the island preview shows
	 * @param world the world being created, for the preview's biomes
	 */
	public static Screen create(Screen parent, FiniteWorldSettings settings, BiomeCatalog catalog, List<String> guaranteedStructures,
			ProfileChoice profiles, IslandPreview.Seed seed, PreviewWorld world, Consumer<FiniteWorldSettings> onSave) {
		SettingsScreen screen = new SettingsScreen(settings, catalog, guaranteedStructures, profiles, seed, world);
		YetAnotherConfigLib config = YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "title"))
				.category(screen.worldCategory())
				.category(screen.biomes.biomeCategory())
				.category(screen.structureCategory())
				.category(new AboutTab(Component.translatable(KEY + "category.about")))
				.save(() -> onSave.accept(screen.drafts.saved.toSettings()))
				.build();
		screen.config = config;
		screen.biomes.ready();
		screen.profile.watch(screen.editableOptions().toList(), () -> screen.pendingDraft().toSettings());
		screen.editableOptions().forEach(option -> option.addEventListener((self, event) -> {
			if (event == OptionEventListener.Event.STATE_CHANGE) {
				screen.preview.changed();
			}
		}));
		return screen.new PreviewScreen(config, parent);
	}

	/** YACL's screen, in which a click on the island preview opens the settings of the biome under the mouse. */
	private final class PreviewScreen extends YACLScreen {
		PreviewScreen(YetAnotherConfigLib config, Screen parent) {
			super(config, parent);
		}

		@Override
		//? if >=26.1 {
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			return event.button() == InputConstants.MOUSE_BUTTON_LEFT && showHoveredBiome() || super.mouseClicked(event, doubleClick);
		}
		//?} else {
		/*public boolean mouseClicked(double mouseX, double mouseY, int button) {
			return button == InputConstants.MOUSE_BUTTON_LEFT && showHoveredBiome() || super.mouseClicked(mouseX, mouseY, button);
		}
		*///?}

		/** False if the mouse is not on the preview. */
		private boolean showHoveredBiome() {
			// Only option tabs draw the preview, so on the About tab the hovered biome is the one of an earlier frame.
			if (popupControllerVisible || !(tabManager.getCurrentTab() instanceof CategoryTab)) {
				return false;
			}
			Optional<Screen> settings = preview.hoveredBiome().flatMap(biome -> biome.unwrapKey())
					.flatMap(key -> biomes.biomeScreen(this, key.identifier().toString()));
			settings.ifPresent(ScreenOptions::show);
			return settings.isPresent();
		}
	}

	private ConfigCategory worldCategory() {
		OptionGroup export = section("save")
				.collapsed(true)
				.option(saveSwitch("export", this::export))
				.option(ScreenOptions.button("save_profile.open", Component.empty(),
						(screen, button) -> ScreenOptions.show(saveProfileScreen(screen)), preview))
				.build();
		Option<String> profileOption = profile.build(drafts.saved.toSettings());
		notSettings.add(profileOption);
		return ConfigCategory.createBuilder()
				.name(Component.translatable(KEY + "category.world"))
				.option(profileOption)
				.group(islandGroup())
				.group(terrainGroup())
				.group(gameplayGroup())
				.group(export)
				.build();
	}

	private OptionGroup islandGroup() {
		islandSize = option("size", drafts.bind(draft -> draft.islandChunks, (draft, value) -> draft.islandChunks = value),
				slider(FiniteWorldSettings.MIN_ISLAND_CHUNKS, FiniteWorldSettings.MAX_ISLAND_CHUNKS, ISLAND_SIZE_STEP,
						value -> Component.translatable(KEY + "chunks_and_blocks", value, value * 16)));
		Option<Integer> margin = option("ocean_margin", drafts.bind(draft -> draft.oceanMarginChunks, (draft, value) -> draft.oceanMarginChunks = value),
				slider(FiniteWorldSettings.MIN_OCEAN_MARGIN_CHUNKS, FiniteWorldSettings.MAX_OCEAN_MARGIN_CHUNKS, 1,
						value -> Component.translatable(KEY + "chunks", value)));
		Option<Integer> roundness = option("island_roundness",
				drafts.bind(draft -> draft.islandRoundness, (draft, value) -> draft.islandRoundness = value),
				slider(0, FiniteWorldSettings.MAX_ISLAND_ROUNDNESS, PERCENT_STEP, value -> Component.translatable(KEY + "percent", value)));
		Option<Integer> deformation = option("outline_deformation",
				drafts.bind(draft -> draft.outlineDeformation, (draft, value) -> draft.outlineDeformation = value),
				slider(0, FiniteWorldSettings.MAX_OUTLINE_DEFORMATION, PERCENT_STEP,
						value -> Component.translatable(KEY + "percent", FiniteWorldSettings.deformationPercent(value))));
		Option<Integer> ruggedness = option("headland_reach", drafts.bind(draft -> draft.headlandReach, (draft, value) -> draft.headlandReach = value),
				slider(0, FiniteWorldSettings.MAX_HEADLAND_REACH, RUGGEDNESS_STEP, value -> Component.translatable(KEY + "percent", value)));
		return section("island")
				.option(ScreenOptions.button("preview.reroll", Component.empty(), (screen, button) -> preview.reroll(), preview))
				.option(islandSize)
				.option(margin)
				.option(roundness)
				.option(deformation)
				.option(ruggedness)
				.build();
	}

	/** Below the island's shape, so the shape and the preview fit on one screen. */
	private OptionGroup terrainGroup() {
		cellSize = option("biome_cell_size",
				drafts.bind(draft -> cellSizeToSlider(draft.biomeCellChunks), (draft, value) -> draft.biomeCellChunks = cellSizeFromSlider(value)),
				slider(AUTOMATIC_CELL_SIZE, FiniteWorldSettings.MAX_BIOME_CELL_CHUNKS, 1, this::cellSizeText));
		return section("terrain")
				.option(cellSize)
				.option(enumOption("biome_variety", BiomeVariety.class,
						drafts.bind(draft -> draft.biomeVariety, (draft, value) -> draft.biomeVariety = value)))
				.option(enumOption("climate_layout", ClimateLayout.class,
						drafts.bind(draft -> draft.climateLayout, (draft, value) -> draft.climateLayout = value)))
				.option(enumOption("inland_water", InlandWater.class,
						drafts.bind(draft -> draft.inlandWater, (draft, value) -> draft.inlandWater = value)))
				.option(steps("mountains", Mountains.values(), draft -> draft.mountains, (draft, value) -> draft.mountains = value))
				.option(steps("rock_formations", RockFrequency.values(), draft -> draft.rockFormations, (draft, value) -> draft.rockFormations = value))
				.build();
	}

	/** A group whose description is the island preview alone. */
	private OptionGroup.Builder section(String name) {
		return OptionGroup.createBuilder().name(Component.translatable(KEY + "section." + name)).description(ScreenOptions.description(preview));
	}

	/** Every option has the island preview above its description, so it shows whatever the pointer is on. */
	private <T> Option<T> option(String setting, Binding<T> binding, Function<Option<T>, ControllerBuilder<T>> controller) {
		return ScreenOptions.option(setting, binding, controller, preview);
	}

	private <T extends Enum<T>> Option<T> enumOption(String setting, Class<T> type, Binding<T> binding) {
		return ScreenOptions.enumOption(setting, type, binding, preview);
	}

	private Component cellSizeText(int value) {
		return value == AUTOMATIC_CELL_SIZE
				? Component.translatable(KEY + "biome_cell_size.automatic", pendingCellChunks())
				: Component.translatable(KEY + "chunks", value);
	}

	/** A slider for settings whose values have an order. */
	private <T extends Enum<T>> Option<Integer> steps(String setting, T[] values, Function<SettingsDraft, T> get, BiConsumer<SettingsDraft, T> set) {
		return option(setting, drafts.bind(draft -> get.apply(draft).ordinal(), (draft, value) -> set.accept(draft, values[value])),
				slider(0, values.length - 1, 1, value -> ScreenOptions.valueText(setting, values[value])));
	}

	private OptionGroup gameplayGroup() {
		return section("gameplay")
				.collapsed(true)
				.option(option("wrapping", drafts.bind(draft -> draft.wrapping, (draft, value) -> draft.wrapping = value), SettingsScreen::onOff))
				.option(option("coastal_spawn", drafts.bind(draft -> draft.coastalSpawn, (draft, value) -> draft.coastalSpawn = value),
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
				.description(ScreenOptions.description(preview, Component.translatable(KEY + setting + ".description")))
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
				.description(ScreenOptions.description(preview, Component.translatable(KEY + "profile_name.description")))
				.binding("", () -> profileName[0], value -> profileName[0] = value)
				.controller(StringControllerBuilder::create)
				.addListener((self, event) -> profileName[0] = self.pendingValue())
				.build();
		notSettings.add(option);
		return option;
	}

	/** A screen of its own for the name and the switch, so the world tab keeps one line for it. */
	private Screen saveProfileScreen(Screen parent) {
		List<Option<?>> options = List.of(profileNameOption(), saveSwitch("save_profile", this::saveProfile));
		return ScreenOptions.subScreen(Component.translatable(KEY + "save_profile"), options, parent);
	}

	private boolean saveProfile() {
		SettingsDraft pending = pendingDraft();
		FiniteWorldSettings settings = pending.toSettings();
		Optional<Profiles.Entry> saved = Profiles.save(profileName[0], settings, draftOf(start).toSettings(), pending.automaticCellSize());
		saved.ifPresent(entry -> profile.add(entry, settings));
		return saved.isPresent();
	}

	/** The guarantee as a whole, then a switch per set, greyed out while the guarantee is off. */
	private ConfigCategory structureCategory() {
		List<Option<Boolean>> sets = new ArrayList<>();
		for (String set : guaranteedStructures) {
			sets.add(Option.<Boolean>createBuilder()
					.name(Component.literal(set))
					.description(ScreenOptions.description(preview, Component.translatable(KEY + "guaranteed_structure.description")))
					.binding(drafts.bind(draft -> !draft.unguaranteedStructures.contains(set), (draft, value) -> {
						if (value) {
							draft.unguaranteedStructures.remove(set);
						} else {
							draft.unguaranteedStructures.add(set);
						}
					}))
					.controller(TickBoxControllerBuilder::create)
					.build());
		}
		Option<Boolean> guarantee = Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + "guarantee_structures"))
				.description(ScreenOptions.description(preview, Component.translatable(KEY + "guarantee_structures.description")))
				.binding(drafts.bind(draft -> draft.guaranteeStructures, (draft, value) -> draft.guaranteeStructures = value))
				.controller(SettingsScreen::onOff)
				.addListener((self, event) -> sets.forEach(option -> option.setAvailable(self.pendingValue())))
				.build();
		OptionGroup.Builder group = section("guaranteed_structures");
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

	/** The starting values with the changes made by hand over these values. */
	private FiniteWorldSettings changedStart(FiniteWorldSettings before) {
		SettingsDraft pending = pendingDraft();
		return Profiles.withChanges(start, pending.toSettings(), before, pending.automaticCellSize());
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

	/** The cell size set so far, automatic resolved. */
	private int pendingCellChunks() {
		int value = cellSize != null ? cellSizeFromSlider(cellSize.pendingValue()) : drafts.saved.biomeCellChunks;
		return value == FiniteWorldSettings.AUTOMATIC ? FiniteWorldSettings.automaticBiomeCellChunks(pendingIslandChunks()) : value;
	}

	private static int cellSizeToSlider(int cellChunks) {
		return cellChunks == FiniteWorldSettings.AUTOMATIC ? AUTOMATIC_CELL_SIZE : cellChunks;
	}

	private static int cellSizeFromSlider(int position) {
		return position == AUTOMATIC_CELL_SIZE ? FiniteWorldSettings.AUTOMATIC : position;
	}
}

package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;
import static de.madbyte.finisterra.client.screen.ScreenOptions.enumOption;
import static de.madbyte.finisterra.client.screen.ScreenOptions.option;

import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.CoastalCliffs;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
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
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.gui.controllers.LabelController;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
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
	/** Mushroom islets need about 11 chunks of margin, so the default margin stays above that at short render distances. */
	private static final int MIN_DEFAULT_MARGIN_CHUNKS = 12;

	private final Drafts drafts;
	private final List<String> guaranteedStructures;
	private final BiomeOptions biomes;
	private @Nullable YetAnotherConfigLib config;
	private @Nullable Option<Integer> islandSize;
	private @Nullable Option<Integer> cellSize;
	private @Nullable Option<Boolean> exportOption;
	private Component exportResult = Component.empty();
	private long exportResultUntil;

	private SettingsScreen(FiniteWorldSettings settings, BiomeCatalog catalog, List<String> guaranteedStructures) {
		this.drafts = new Drafts(new SettingsDraft(settings, catalog.biomes(), guaranteedStructures),
				new SettingsDraft(FiniteWorldSettings.DEFAULT.withOceanMarginChunks(defaultMarginChunks()), catalog.biomes(), guaranteedStructures));
		this.guaranteedStructures = guaranteedStructures;
		this.biomes = new BiomeOptions(drafts, catalog, this::pendingIslandChunks, this::pendingCellChunks);
	}

	/** The player's render distance, so the seam stays out of sight; config files and servers keep the fixed default. */
	public static int defaultMarginChunks() {
		int renderDistance = Minecraft.getInstance().options.renderDistance().get();
		return Math.clamp(renderDistance, MIN_DEFAULT_MARGIN_CHUNKS, FiniteWorldSettings.MAX_OCEAN_MARGIN_CHUNKS);
	}

	public static Screen create(Screen parent, FiniteWorldSettings settings, BiomeCatalog catalog, List<String> guaranteedStructures,
			Consumer<FiniteWorldSettings> onSave) {
		SettingsScreen screen = new SettingsScreen(settings, catalog, guaranteedStructures);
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
		return config.generateScreen(parent);
	}

	private ConfigCategory worldCategory() {
		OptionGroup export = OptionGroup.createBuilder().name(Component.translatable(KEY + "export")).option(exportOption()).build();
		return ConfigCategory.createBuilder()
				.name(Component.translatable(KEY + "category.world"))
				.group(islandGroup())
				.group(gameplayGroup())
				.group(export)
				.build();
	}

	private OptionGroup islandGroup() {
		SettingsDraft saved = drafts.saved;
		SettingsDraft defaults = drafts.defaults;
		islandSize = option("size", defaults.islandChunks, () -> saved.islandChunks, value -> drafts.target.islandChunks = value,
				slider(FiniteWorldSettings.MIN_ISLAND_CHUNKS, FiniteWorldSettings.MAX_ISLAND_CHUNKS, ISLAND_SIZE_STEP,
						value -> Component.translatable(KEY + "chunks_and_blocks", value, value * 16)));
		cellSize = option("biome_cell_size", AUTOMATIC_CELL_SIZE, () -> saved.automaticCellSize() ? AUTOMATIC_CELL_SIZE : saved.biomeCellChunks,
				value -> drafts.target.biomeCellChunks = value == AUTOMATIC_CELL_SIZE ? FiniteWorldSettings.AUTOMATIC : value,
				slider(AUTOMATIC_CELL_SIZE, FiniteWorldSettings.MAX_BIOME_CELL_CHUNKS, 1, this::cellSizeText));
		Option<Integer> margin = option("ocean_margin", defaults.oceanMarginChunks, () -> saved.oceanMarginChunks,
				value -> drafts.target.oceanMarginChunks = value,
				slider(FiniteWorldSettings.MIN_OCEAN_MARGIN_CHUNKS, FiniteWorldSettings.MAX_OCEAN_MARGIN_CHUNKS, 1,
						value -> Component.translatable(KEY + "chunks", value)));
		Option<Integer> roundness = option("island_roundness", defaults.islandRoundness, () -> saved.islandRoundness,
				value -> drafts.target.islandRoundness = value,
				slider(0, FiniteWorldSettings.MAX_ISLAND_ROUNDNESS, ROUNDNESS_STEP, value -> Component.translatable(KEY + "percent", value)));
		return OptionGroup.createBuilder()
				.name(Component.translatable(KEY + "section.island"))
				.option(islandSize)
				.option(margin)
				.option(roundness)
				.option(cellSize)
				.option(enumOption("biome_variety", BiomeVariety.class, defaults.biomeVariety, () -> saved.biomeVariety,
						value -> drafts.target.biomeVariety = value))
				.option(enumOption("climate_layout", ClimateLayout.class, defaults.climateLayout, () -> saved.climateLayout,
						value -> drafts.target.climateLayout = value))
				.option(enumOption("inland_water", InlandWater.class, defaults.inlandWater, () -> saved.inlandWater,
						value -> drafts.target.inlandWater = value))
				.option(steps("mountains", Mountains.values(), defaults.mountains, () -> saved.mountains, value -> drafts.target.mountains = value))
				.option(steps("coastal_cliffs", CoastalCliffs.values(), defaults.coastalCliffs, () -> saved.coastalCliffs,
						value -> drafts.target.coastalCliffs = value))
				.option(steps("rock_formations", RockFrequency.values(), defaults.rockFormations, () -> saved.rockFormations,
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
				slider(0, values.length - 1, 1, value -> Component.translatable(KEY + setting + "." + SettingsCodecs.serializedName(values[value]))));
	}

	private OptionGroup gameplayGroup() {
		SettingsDraft saved = drafts.saved;
		SettingsDraft defaults = drafts.defaults;
		return OptionGroup.createBuilder()
				.name(Component.translatable(KEY + "section.gameplay"))
				.option(option("wrapping", defaults.wrapping, () -> saved.wrapping, value -> drafts.target.wrapping = value, SettingsScreen::onOff))
				.option(option("coastal_spawn", defaults.coastalSpawn, () -> saved.coastalSpawn, value -> drafts.target.coastalSpawn = value,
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
	 * A switch rather than a button, as its text can show the result for a moment. Switched on, it exports and goes back off
	 * at once, so clicking leaves no unsaved change.
	 */
	private Option<Boolean> exportOption() {
		Option<Boolean> option = Option.<Boolean>createBuilder()
				.name(Component.translatable(KEY + "export"))
				.description(OptionDescription.of(Component.translatable(KEY + "export.description")))
				.binding(false, () -> false, value -> { })
				.addListener((self, event) -> {
					if (event == OptionEventListener.Event.STATE_CHANGE && self.pendingValue()) {
						exportResult = Component.translatable(KEY + (export() ? "export.done" : "export.failed"));
						exportResultUntil = System.currentTimeMillis() + EXPORT_RESULT_MILLIS;
						self.requestSet(false);
					}
				})
				.controller(self -> BooleanControllerBuilder.create(self).formatValue(value -> System.currentTimeMillis() < exportResultUntil
						? exportResult
						: Component.translatable(KEY + "export.run")))
				.build();
		exportOption = option;
		return option;
	}

	private ConfigCategory structureCategory() {
		OptionGroup.Builder group = OptionGroup.createBuilder().name(Component.translatable(KEY + "section.guaranteed_structures"));
		for (String set : guaranteedStructures) {
			group.option(Option.<Boolean>createBuilder()
					.name(Component.literal(set))
					.description(OptionDescription.of(Component.translatable(KEY + "guaranteed_structure.description")))
					.binding(true, () -> !drafts.saved.unguaranteedStructures.contains(set), value -> {
						if (value) {
							drafts.target.unguaranteedStructures.remove(set);
						} else {
							drafts.target.unguaranteedStructures.add(set);
						}
					})
					.controller(TickBoxControllerBuilder::create)
					.build());
		}
		return ConfigCategory.createBuilder().name(Component.translatable(KEY + "category.structures")).group(group.build()).build();
	}

	/** Writes the values set so far, saved or not, into a copy of the draft and saves that as the server config. */
	@SuppressWarnings("unchecked")
	private boolean export() {
		SettingsDraft pending = new SettingsDraft(drafts.saved.toSettings(), drafts.saved.biomeRules.keySet(), guaranteedStructures);
		drafts.target = pending;
		try {
			config.categories().stream()
					.flatMap(category -> category.groups().stream())
					.flatMap(group -> group.options().stream())
					.filter(option -> option != exportOption && !(option instanceof ButtonOption) && !(option.controller() instanceof LabelController))
					.forEach(option -> ((Option<Object>) option).binding().setValue(option.pendingValue()));
		} finally {
			drafts.target = drafts.saved;
		}
		return ServerConfig.export(pending.toSettings(), pending.automaticCellSize());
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

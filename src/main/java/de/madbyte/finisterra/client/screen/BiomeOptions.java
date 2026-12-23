package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.ServerTexts.biomeName;
import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import de.madbyte.finisterra.client.screen.ScreenOptions.Label;
import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.BiomeTableModel;
import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.platform.Platform;

import dev.isxander.yacl3.api.Binding;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.controller.CyclingListControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.gui.YACLScreen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The biome tab: per mod a collapsed group with a summary, a toggle and per biome a switch, its tier and its weight. Group
 * summaries and the frequency words follow the values set so far.
 */
final class BiomeOptions {
	/** The weights the slider moves over; every default weight is one of them. */
	private static final int[] WEIGHT_STEPS = {1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60, 70, 80, 90, 100};
	/** Roughly half of (island size / cell size)² are island cells. */
	private static final double ISLAND_CELL_SHARE = 0.5;
	/** Cells a weight asks for, as bounds between the words very rare … very common. */
	private static final double[] FREQUENCY_BOUNDS = {0.2, 0.6, 1.5, 4.0};
	private static final String[] FREQUENCIES = {"very_rare", "rare", "normal", "common", "very_common"};
	private static final int NORMAL = 2;
	private static final int MUTED = 0xA0A0A0;

	private final Drafts drafts;
	private final BiomeCatalog catalog;
	private final BiomeTableModel table;
	private final IntSupplier islandChunks;
	private final IntSupplier cellChunks;
	private final IslandPreview preview;
	private final Function<String, Optional<BiomeLook>> looks;
	/** The single-biome option and its values, for the list that picks one. */
	private Option<String> singleBiome;
	private List<String> singleBiomeValues = List.of();
	private final Map<String, Option<Boolean>> enabledOptions = new HashMap<>();
	private final Map<String, Option<BiomeTier>> tierOptions = new HashMap<>();
	private final Map<String, Option<Integer>> weightOptions = new HashMap<>();
	private final Map<String, Label> summaries = new HashMap<>();
	/** The summary as the last line of a group's description, which the description box reads anew while it shows. */
	private final Map<String, MutableComponent> groupDescriptions = new HashMap<>();
	private boolean ready;
	/** Weights of the biomes with cells, the enabled ones and all, from the values set so far. */
	private int enabledWeight;
	private int allWeight;

	/**
	 * @param islandChunks the island size set so far
	 * @param cellChunks   the cell size set so far, automatic resolved
	 * @param preview      the island preview, above every description
	 * @param looks        weather and colours of a biome, for its description
	 */
	BiomeOptions(Drafts drafts, BiomeCatalog catalog, IntSupplier islandChunks, IntSupplier cellChunks, IslandPreview preview,
			Function<String, Optional<BiomeLook>> looks) {
		this.drafts = drafts;
		this.catalog = catalog;
		this.table = new BiomeTableModel(catalog, biome -> biomeName(biome).getString(), BiomeOptions::modName);
		this.islandChunks = islandChunks;
		this.cellChunks = cellChunks;
		this.preview = preview;
		this.looks = looks;
	}

	/** Once all options exist. */
	void ready() {
		ready = true;
		updateSummaries();
	}

	ConfigCategory biomeCategory() {
		ConfigCategory.Builder category = ConfigCategory.createBuilder().name(Component.translatable(KEY + "category.biomes"))
				.option(singleBiomeOption())
				.option(singleBiomePicker());
		table.groups().forEach((namespace, kinds) -> {
			OptionGroup.Builder group = modGroup(namespace);
			Label summary = Label.of(Component.empty(), ScreenOptions.description(preview, Component.translatable(KEY + "group.summary.description")));
			summaries.put(namespace, summary);
			group.option(summary.option()).option(groupToggle(namespace));
			kinds.forEach((kind, biomes) -> {
				String kindKey = KEY + "kind." + SettingsCodecs.serializedName(kind);
				Component kindText = Component.translatable(kindKey + ".description");
				group.option(Label.of(Component.translatable(kindKey), ScreenOptions.description(preview, kindText)).option());
				biomes.forEach(biome -> group.options(biomeOptions(biome)));
			});
			category.group(group.build());
		});
		return category.build();
	}

	/** "Off", then the land biomes with cells by name; a biome from the config that is none of them stays selectable. */
	private Option<String> singleBiomeOption() {
		singleBiomeValues = new ArrayList<>();
		singleBiomeValues.add("");
		catalog.biomes().stream()
				.filter(catalog::hasCells)
				.sorted(Comparator.comparing(biome -> biomeName(biome).getString().toLowerCase(Locale.ROOT)))
				.forEach(singleBiomeValues::add);
		if (!singleBiomeValues.contains(drafts.saved.singleBiome)) {
			singleBiomeValues.add(drafts.saved.singleBiome);
		}
		singleBiome = Option.<String>createBuilder()
				.name(Component.translatable(KEY + "single_biome"))
				.description(ScreenOptions.description(preview, Component.translatable(KEY + "single_biome.description")))
				.binding(drafts.bind(draft -> draft.singleBiome, (draft, value) -> draft.singleBiome = value))
				.controller(option -> CyclingListControllerBuilder.create(option).values(singleBiomeValues)
						.formatValue(value -> value.isEmpty() ? Component.translatable(KEY + "single_biome.off") : biomeName(value)))
				.build();
		return singleBiome;
	}

	/** A list of its own with YACL's search, as a cycling list is too long; a click takes the biome back to the screen. */
	private ButtonOption singleBiomePicker() {
		return ScreenOptions.button("single_biome.choose", Component.empty(), (screen, button) -> ScreenOptions.show(singleBiomeScreen(screen)), preview);
	}

	private Screen singleBiomeScreen(YACLScreen parent) {
		List<ButtonOption> buttons = new ArrayList<>();
		for (String biome : singleBiomeValues) {
			Component name = biome.isEmpty() ? Component.translatable(KEY + "single_biome.off") : biomeName(biome);
			buttons.add(ButtonOption.createBuilder()
					.name(biome.equals(singleBiome.pendingValue()) ? Component.literal("\u2714 ").append(name) : name)
					.text(Component.empty())
					.action((screen, button) -> {
						singleBiome.requestSet(biome);
						screen.onClose();
					})
					.build());
		}
		return ScreenOptions.subScreen(Component.translatable(KEY + "single_biome"), buttons, parent);
	}

	/** A collapsed group whose description starts with the summary of the mod's biomes. */
	private OptionGroup.Builder modGroup(String namespace) {
		MutableComponent summary = Component.empty();
		groupDescriptions.put(namespace, summary);
		Component text = namespace.equals(BiomeTableModel.VANILLA)
				? Component.translatable(KEY + "group.vanilla.description")
				: Component.translatable(KEY + "group.mod.description", modName(namespace));
		return OptionGroup.createBuilder()
				.name(Component.literal(modName(namespace)))
				.description(ScreenOptions.description(preview, summary, Component.empty(), text))
				.collapsed(true);
	}

	/** A biome's switch, then its tier and its weight if it has them. */
	private List<Option<?>> biomeOptions(String biome) {
		List<Option<?>> options = new ArrayList<>();
		options.add(tabOption(enabledOptions, biome, enabledBuilder(biome), BiomeRule::enabled, BiomeRule::withEnabled));
		if (catalog.hasTier(biome)) {
			options.add(tabOption(tierOptions, biome, tierBuilder(biome), BiomeRule::tier, BiomeRule::withTier));
		}
		if (catalog.hasCells(biome)) {
			options.add(tabOption(weightOptions, biome, weightBuilder(biome), rule -> weightStep(rule.weight()),
					(rule, step) -> rule.withWeight(weightAt(step, rule.weight()))));
		}
		return options;
	}

	/**
	 * The options of a biome from the biome tab in a screen of their own, for a click on the island preview. They set the
	 * options of the biome tab at once, which keep the values, so the screen needs no save of its own.
	 */
	Optional<Screen> biomeScreen(Screen parent, String biome) {
		Option<Boolean> enabled = enabledOptions.get(biome);
		if (enabled == null) {
			return Optional.empty();
		}
		List<Option<?>> options = new ArrayList<>(List.of(linked(enabledBuilder(biome), enabled)));
		Option<BiomeTier> tier = tierOptions.get(biome);
		if (tier != null) {
			options.add(linked(tierBuilder(biome), tier));
		}
		Option<Integer> weight = weightOptions.get(biome);
		if (weight != null) {
			options.add(linked(weightBuilder(biome), weight));
		}
		return Optional.of(ScreenOptions.subScreen(biomeName(biome), options, parent));
	}

	/** An option of the biome screen that reads and sets the option of the biome tab. */
	private static <T> Option<T> linked(Option.Builder<T> builder, Option<T> tabOption) {
		return builder.binding(Binding.generic(tabOption.binding().defaultValue(), tabOption::pendingValue, tabOption::requestSet))
				.instant(true)
				.build();
	}

	/** An option of the biome tab, bound to a part of the biome's rule and kept for the summaries and the biome screen. */
	private <T> Option<T> tabOption(Map<String, Option<T>> kept, String biome, Option.Builder<T> builder, Function<BiomeRule, T> get,
			BiFunction<BiomeRule, T, BiomeRule> set) {
		Option<T> option = builder.binding(drafts.bind(draft -> get.apply(draft.biomeRules.get(biome)),
				(draft, value) -> draft.biomeRules.computeIfPresent(biome, (key, rule) -> set.apply(rule, value)))).build();
		kept.put(biome, option);
		return option;
	}

	/** The options without a binding, shared by the biome tab and the biome screen. */
	private Option.Builder<Boolean> enabledBuilder(String biome) {
		return Option.<Boolean>createBuilder()
				.name(biomeName(biome))
				.description(biomeDescription(biome))
				.controller(TickBoxControllerBuilder::create)
				.addListener((self, event) -> updateSummaries());
	}

	private Option.Builder<BiomeTier> tierBuilder(String biome) {
		return Option.<BiomeTier>createBuilder()
				.name(Component.translatable(KEY + "biome.tier", biomeName(biome)))
				.description(ScreenOptions.description(preview, Component.translatable(KEY + "tier.description")))
				.controller(self -> EnumControllerBuilder.create(self).enumClass(BiomeTier.class)
						.formatValue(value -> Component.translatable("finisterra.tier." + SettingsCodecs.serializedName(value))))
				.addListener((self, event) -> updateSummaries());
	}

	/** The slider moves over {@link #WEIGHT_STEPS}, see {@link #weightAt}. */
	private Option.Builder<Integer> weightBuilder(String biome) {
		return Option.<Integer>createBuilder()
				.name(Component.translatable(KEY + "biome.weight", biomeName(biome)))
				.description(ScreenOptions.description(preview, Component.translatable(KEY + "weight.description")))
				.controller(self -> IntegerSliderControllerBuilder.create(self).range(0, WEIGHT_STEPS.length - 1).step(1)
						.formatValue(value -> weightLabel(biome, WEIGHT_STEPS[value])))
				.addListener((self, event) -> updateSummaries());
	}

	/** Switches all biomes of the group off if any is on, otherwise all on. */
	private ButtonOption groupToggle(String namespace) {
		return ScreenOptions.button("group.toggle", Component.translatable(KEY + "group.apply"), (screen, button) -> {
			List<Option<Boolean>> switches = table.biomesOf(namespace).stream().map(enabledOptions::get).toList();
			boolean anyOn = switches.stream().anyMatch(Option::pendingValue);
			switches.forEach(option -> option.requestSet(!anyOn));
		}, preview);
	}

	/** The rules as set so far. */
	private Map<String, BiomeRule> pendingRules() {
		Map<String, BiomeRule> rules = new HashMap<>();
		drafts.saved.biomeRules.keySet().forEach(biome -> rules.put(biome, pendingRule(biome)));
		return rules;
	}

	private BiomeRule pendingRule(String biome) {
		BiomeRule rule = drafts.saved.biomeRules.get(biome);
		Option<BiomeTier> tier = tierOptions.get(biome);
		Option<Integer> weight = weightOptions.get(biome);
		return new BiomeRule(enabledOptions.get(biome).pendingValue(), tier != null ? tier.pendingValue() : rule.tier(),
				weight != null ? weightAt(weight.pendingValue(), rule.weight()) : rule.weight());
	}

	/** Enabled biomes per group and the share of the island their weights ask for. */
	private void updateSummaries() {
		if (!ready) {
			return;
		}
		Map<String, BiomeRule> rules = pendingRules();
		enabledWeight = rules.entrySet().stream()
				.filter(entry -> entry.getValue().enabled() && catalog.hasCells(entry.getKey()))
				.mapToInt(entry -> entry.getValue().weight())
				.sum();
		allWeight = rules.entrySet().stream().filter(entry -> catalog.hasCells(entry.getKey())).mapToInt(entry -> entry.getValue().weight()).sum();
		summaries.forEach((namespace, label) -> {
			BiomeTableModel.GroupSummary summary = table.summary(namespace, rules);
			// Without land biomes, the world uses all biomes, see FiniteBiomeSource.usesAllBiomes.
			Component text = enabledWeight > 0
					? Component.translatable(KEY + "group.summary", summary.enabled(), summary.total(),
							String.format(Locale.ROOT, "%.0f", 100.0 * summary.cellWeight() / enabledWeight))
					: Component.translatable(KEY + "group.summary.no_land").withStyle(ChatFormatting.RED);
			label.set(text);
			MutableComponent description = groupDescriptions.get(namespace);
			description.getSiblings().clear();
			description.append(text);
		});
	}

	/**
	 * The weight with how often the biome appears, from the cells it asks for; for random biomes below one cell that is
	 * their chance of one. Guaranteed biomes are at least "normal", as they get a cell anyway (standard ones if the island
	 * has room). A disabled biome is compared with all biomes, so that its word stays when it is switched off.
	 */
	private Component weightLabel(String biome, int weight) {
		if (!ready) {
			return Component.literal(Integer.toString(weight));
		}
		BiomeRule rule = pendingRule(biome);
		int total = rule.enabled() ? enabledWeight : allWeight;
		if (total <= 0) {
			return Component.literal(Integer.toString(weight));
		}
		double perAxis = (double) islandChunks.getAsInt() / cellChunks.getAsInt();
		double cells = Math.max(1.0, Math.round(ISLAND_CELL_SHARE * perAxis * perAxis)) * weight / total;
		int level = 0;
		while (level < FREQUENCY_BOUNDS.length && cells >= FREQUENCY_BOUNDS[level]) {
			level++;
		}
		if (rule.tier() != BiomeTier.RANDOM) {
			level = Math.max(level, NORMAL);
		}
		return Component.translatable(KEY + "weight_frequency", weight, Component.translatable(KEY + "frequency." + FREQUENCIES[level]));
	}

	/** The biome's id, weather and colours, before a note for biomes without cells. */
	private OptionDescription biomeDescription(String biome) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal(biome).withColor(MUTED));
		looks.apply(biome).ifPresent(look -> lines.addAll(look.lines()));
		if (catalog.withoutCells().contains(biome)) {
			lines.add(Component.empty());
			lines.add(Component.translatable(KEY + "without_cells"));
		}
		return ScreenOptions.description(preview, lines.toArray(Component[]::new));
	}

	/** The weight at a slider step; a weight between the steps stays as it is until the slider moves. */
	private static int weightAt(int step, int weight) {
		return weightStep(weight) == step ? weight : WEIGHT_STEPS[step];
	}

	/** The step a weight lies on, or the next one above it. */
	private static int weightStep(int weight) {
		return IntStream.range(0, WEIGHT_STEPS.length).filter(i -> WEIGHT_STEPS[i] >= weight).findFirst().orElse(WEIGHT_STEPS.length - 1);
	}

	private static String modName(String namespace) {
		return Platform.INSTANCE.namespaceName(namespace);
	}

}

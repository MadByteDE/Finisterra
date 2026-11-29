package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import de.madbyte.finisterra.client.screen.ScreenOptions.Label;
import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeKind;
import de.madbyte.finisterra.config.BiomeProfile;
import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.BiomeTableModel;
import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.platform.Platform;

import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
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
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.biome.Climate;

/**
 * The biome tabs: a profile and one group per mod with a switch per biome, and the tier and weight of each biome in a
 * second tab. Group summaries and the frequency words follow the values set so far.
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
	private static final Map<String, Function<Climate.ParameterPoint, Climate.Parameter>> CLIMATE_PARAMETERS = Map.of(
			"temperature", Climate.ParameterPoint::temperature, "humidity", Climate.ParameterPoint::humidity,
			"continentalness", Climate.ParameterPoint::continentalness, "erosion", Climate.ParameterPoint::erosion,
			"weirdness", Climate.ParameterPoint::weirdness, "depth", Climate.ParameterPoint::depth);
	private static final List<String> CLIMATE_ORDER = List.of("temperature", "humidity", "continentalness", "erosion", "weirdness", "depth");

	private final Drafts drafts;
	private final BiomeCatalog catalog;
	private final BiomeTableModel table;
	private final IntSupplier islandChunks;
	private final IntSupplier cellChunks;
	/** The single-biome option and its values, for the list that picks one. */
	private Option<String> singleBiome;
	private List<String> singleBiomeValues = List.of();
	private final Map<String, Option<Boolean>> enabledOptions = new HashMap<>();
	private final Map<String, Option<BiomeTier>> tierOptions = new HashMap<>();
	private final Map<String, Option<Integer>> weightOptions = new HashMap<>();
	private final Map<String, Label> summaries = new HashMap<>();
	/** The summary as the last line of a group's description, which the description box reads anew while it shows. */
	private final Map<String, MutableComponent> groupDescriptions = new HashMap<>();
	private BiomeProfile profile = BiomeProfile.STANDARD;
	private boolean ready;
	/** Weights of the biomes with cells, the enabled ones and all, from the values set so far. */
	private int enabledWeight;
	private int allWeight;

	/**
	 * @param islandChunks the island size set so far
	 * @param cellChunks   the cell size set so far, automatic resolved
	 */
	BiomeOptions(Drafts drafts, BiomeCatalog catalog, IntSupplier islandChunks, IntSupplier cellChunks) {
		this.drafts = drafts;
		this.catalog = catalog;
		this.table = new BiomeTableModel(catalog, biome -> biomeName(biome).getString(), BiomeOptions::modName);
		this.islandChunks = islandChunks;
		this.cellChunks = cellChunks;
	}

	/** Once all options exist. */
	void ready() {
		ready = true;
		updateSummaries();
	}

	ConfigCategory biomeCategory() {
		// Choosing a profile applies it; changing biomes afterwards keeps its name.
		profile = BiomeProfile.matching(drafts.saved.biomeRules, catalog.modClimates()).orElse(BiomeProfile.STANDARD);
		Option<BiomeProfile> profileOption = Option.<BiomeProfile>createBuilder()
				.name(Component.translatable(KEY + "profile"))
				.description(OptionDescription.of(Component.translatable(KEY + "profile.description")))
				.binding(profile, () -> profile, value -> profile = value)
				.controller(option -> EnumControllerBuilder.create(option).enumClass(BiomeProfile.class)
						.formatValue(value -> Component.translatable(KEY + "profile." + SettingsCodecs.serializedName(value))))
				.addListener((option, event) -> {
					if (event == OptionEventListener.Event.STATE_CHANGE) {
						applyProfile(option.pendingValue());
					}
				})
				.build();
		ConfigCategory.Builder category = ConfigCategory.createBuilder().name(Component.translatable(KEY + "category.biomes"))
				.option(singleBiomeOption())
				.option(singleBiomePicker())
				.option(profileOption);
		table.groups().forEach((namespace, kinds) -> {
			OptionGroup.Builder group = group(namespace);
			Label summary = Label.of(Component.empty(), OptionDescription.of(Component.translatable(KEY + "group.summary.description")));
			summaries.put(namespace, summary);
			group.option(summary.option()).option(groupToggle(namespace));
			kinds.forEach((kind, biomes) -> {
				String kindKey = KEY + "kind." + SettingsCodecs.serializedName(kind);
				group.option(Label.of(Component.translatable(kindKey), OptionDescription.of(Component.translatable(kindKey + ".description"))).option());
				biomes.forEach(biome -> group.option(enabledOption(biome)));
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
				.description(OptionDescription.of(Component.translatable(KEY + "single_biome.description")))
				.binding(drafts.defaults.singleBiome, () -> drafts.saved.singleBiome, value -> drafts.target.singleBiome = value)
				.controller(option -> CyclingListControllerBuilder.create(option).values(singleBiomeValues)
						.formatValue(value -> value.isEmpty() ? Component.translatable(KEY + "single_biome.off") : biomeName(value)))
				.build();
		return singleBiome;
	}

	/** A list of its own with YACL's search, as a cycling list is too long; a click takes the biome back to the screen. */
	private ButtonOption singleBiomePicker() {
		return ButtonOption.createBuilder()
				.name(Component.translatable(KEY + "single_biome.choose"))
				.text(Component.empty())
				.description(OptionDescription.of(Component.translatable(KEY + "single_biome.choose.description")))
				.action(screen -> ScreenOptions.show(singleBiomeScreen(screen)))
				.build();
	}

	private Screen singleBiomeScreen(YACLScreen parent) {
		ConfigCategory.Builder category = ConfigCategory.createBuilder().name(Component.translatable(KEY + "single_biome"));
		for (String biome : singleBiomeValues) {
			Component name = biome.isEmpty() ? Component.translatable(KEY + "single_biome.off") : biomeName(biome);
			category.option(ButtonOption.createBuilder()
					.name(biome.equals(singleBiome.pendingValue()) ? Component.literal("\u2714 ").append(name) : name)
					.text(Component.empty())
					.action(screen -> {
						singleBiome.requestSet(biome);
						screen.onClose();
					})
					.build());
		}
		return YetAnotherConfigLib.createBuilder()
				.title(Component.translatable(KEY + "single_biome"))
				.category(category.build())
				.save(() -> {
				})
				.build()
				.generateScreen(parent);
	}

	/** Tier and weight per biome, in the same groups. */
	ConfigCategory weightingCategory() {
		ConfigCategory.Builder category = ConfigCategory.createBuilder().name(Component.translatable(KEY + "category.weighting"));
		table.groups().forEach((namespace, kinds) -> {
			OptionGroup.Builder group = group(namespace);
			kinds.values().stream().flatMap(List::stream).forEach(biome -> {
				if (catalog.hasTier(biome)) {
					group.option(tierOption(biome));
				}
				if (catalog.hasCells(biome)) {
					group.option(weightOption(biome));
				}
			});
			category.group(group.build());
		});
		return category.build();
	}

	private OptionGroup.Builder group(String namespace) {
		Component description = namespace.equals(BiomeTableModel.VANILLA)
				? Component.translatable(KEY + "group.vanilla.description")
				: Component.translatable(KEY + "group.mod.description", modName(namespace));
		MutableComponent summary = groupDescriptions.computeIfAbsent(namespace, key -> Component.empty());
		return OptionGroup.createBuilder()
				.name(Component.literal(modName(namespace)))
				.description(OptionDescription.of(description, Component.empty(), summary))
				.collapsed(true);
	}

	private Option<Boolean> enabledOption(String biome) {
		Option<Boolean> option = Option.<Boolean>createBuilder()
				.name(biomeName(biome))
				.binding(drafts.defaults.biomeRules.get(biome).enabled(), () -> drafts.saved.biomeRules.get(biome).enabled(),
						value -> drafts.target.biomeRules.computeIfPresent(biome, (key, rule) -> rule.withEnabled(value)))
				.description(biomeDescription(biome))
				.controller(TickBoxControllerBuilder::create)
				.addListener((self, event) -> updateSummaries())
				.build();
		enabledOptions.put(biome, option);
		return option;
	}

	private Option<BiomeTier> tierOption(String biome) {
		Option<BiomeTier> option = Option.<BiomeTier>createBuilder()
				.name(Component.translatable(KEY + "biome.tier", biomeName(biome)))
				.binding(drafts.defaults.biomeRules.get(biome).tier(), () -> drafts.saved.biomeRules.get(biome).tier(),
						value -> drafts.target.biomeRules.computeIfPresent(biome, (key, rule) -> rule.withTier(value)))
				.description(OptionDescription.of(Component.translatable(KEY + "tier.description")))
				.controller(self -> EnumControllerBuilder.create(self).enumClass(BiomeTier.class)
						.formatValue(value -> Component.translatable("finisterra.tier." + SettingsCodecs.serializedName(value))))
				.addListener((self, event) -> updateSummaries())
				.build();
		tierOptions.put(biome, option);
		return option;
	}

	/** The slider moves over {@link #WEIGHT_STEPS}; a weight between the steps stays as it is until the slider moves. */
	private Option<Integer> weightOption(String biome) {
		Option<Integer> option = Option.<Integer>createBuilder()
				.name(Component.translatable(KEY + "biome.weight", biomeName(biome)))
				.binding(weightStep(drafts.defaults.biomeRules.get(biome).weight()), () -> weightStep(drafts.saved.biomeRules.get(biome).weight()),
						value -> drafts.target.biomeRules.computeIfPresent(biome,
								(key, rule) -> weightStep(rule.weight()) == value ? rule : rule.withWeight(WEIGHT_STEPS[value])))
				.description(OptionDescription.of(Component.translatable(KEY + "weight.description")))
				.controller(self -> IntegerSliderControllerBuilder.create(self).range(0, WEIGHT_STEPS.length - 1).step(1)
						.formatValue(value -> weightLabel(biome, WEIGHT_STEPS[value])))
				.addListener((self, event) -> updateSummaries())
				.build();
		weightOptions.put(biome, option);
		return option;
	}

	/** Switches all biomes of the group off if any is on, otherwise all on. */
	private ButtonOption groupToggle(String namespace) {
		return ButtonOption.createBuilder()
				.name(Component.translatable(KEY + "group.toggle"))
				.text(Component.translatable(KEY + "group.apply"))
				.description(OptionDescription.of(Component.translatable(KEY + "group.toggle.description")))
				.action((screen, button) -> {
					List<Option<Boolean>> switches = table.biomesOf(namespace).stream().map(enabledOptions::get).toList();
					boolean anyOn = switches.stream().anyMatch(Option::pendingValue);
					switches.forEach(option -> option.requestSet(!anyOn));
				})
				.build();
	}

	/** Sets the profile's rules in the options; they are saved with the other changes. */
	private void applyProfile(BiomeProfile chosen) {
		chosen.rulesFor(drafts.saved.biomeRules.keySet(), catalog.modClimates()).forEach((biome, rule) -> {
			enabledOptions.get(biome).requestSet(rule.enabled());
			if (tierOptions.containsKey(biome)) {
				tierOptions.get(biome).requestSet(rule.tier());
			}
			if (weightOptions.containsKey(biome)) {
				weightOptions.get(biome).requestSet(weightStep(rule.weight()));
			}
		});
	}

	/** The rules as set so far. */
	private Map<String, BiomeRule> pendingRules() {
		Map<String, BiomeRule> rules = new HashMap<>();
		drafts.saved.biomeRules.forEach((biome, rule) -> {
			Option<Boolean> enabled = enabledOptions.get(biome);
			Option<BiomeTier> tier = tierOptions.get(biome);
			Option<Integer> weight = weightOptions.get(biome);
			rules.put(biome, new BiomeRule(enabled.pendingValue(), tier != null ? tier.pendingValue() : rule.tier(),
					weight != null && weight.pendingValue() != weightStep(rule.weight()) ? WEIGHT_STEPS[weight.pendingValue()] : rule.weight()));
		});
		return rules;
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
		boolean enabled = enabledOptions.get(biome).pendingValue();
		int total = enabled ? enabledWeight : allWeight;
		if (total <= 0) {
			return Component.literal(Integer.toString(weight));
		}
		double perAxis = (double) islandChunks.getAsInt() / cellChunks.getAsInt();
		double cells = Math.max(1.0, Math.round(ISLAND_CELL_SHARE * perAxis * perAxis)) * weight / total;
		int level = 0;
		while (level < FREQUENCY_BOUNDS.length && cells >= FREQUENCY_BOUNDS[level]) {
			level++;
		}
		Option<BiomeTier> tier = tierOptions.get(biome);
		if (tier != null && tier.pendingValue() != BiomeTier.RANDOM) {
			level = Math.max(level, NORMAL);
		}
		return Component.translatable(KEY + "weight_frequency", weight, Component.translatable(KEY + "frequency." + FREQUENCIES[level]));
	}

	/** The biome's climate as the parameter list has it (not translated), after a note for biomes without cells. */
	private OptionDescription biomeDescription(String biome) {
		List<Component> lines = new ArrayList<>();
		if (catalog.withoutCells().contains(biome)) {
			lines.add(Component.translatable(KEY + "without_cells"));
			lines.add(Component.empty());
		}
		lines.add(Component.literal(biome).withColor(MUTED));
		List<Climate.ParameterPoint> points = catalog.climates().getOrDefault(biome, List.of());
		CLIMATE_ORDER.forEach(name -> lines.add(Component.literal(name + ": " + ranges(points.stream().map(CLIMATE_PARAMETERS.get(name)).toList()))));
		return OptionDescription.createBuilder().text(lines).build();
	}

	/** The ranges a biome covers in one climate parameter, overlapping ones merged. */
	private static String ranges(List<Climate.Parameter> parameters) {
		List<float[]> merged = new ArrayList<>();
		parameters.stream()
				.map(parameter -> new float[] {Climate.unquantizeCoord(parameter.min()), Climate.unquantizeCoord(parameter.max())})
				.sorted(Comparator.comparingDouble(range -> range[0]))
				.forEach(range -> {
					if (!merged.isEmpty() && range[0] <= merged.getLast()[1]) {
						merged.getLast()[1] = Math.max(merged.getLast()[1], range[1]);
					} else {
						merged.add(range);
					}
				});
		return merged.stream()
				.map(range -> range[0] == range[1] ? format(range[0]) : format(range[0]) + " … " + format(range[1]))
				.collect(Collectors.joining(", "));
	}

	private static String format(float value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}

	private static int weightStep(int weight) {
		return IntStream.range(0, WEIGHT_STEPS.length).filter(i -> WEIGHT_STEPS[i] >= weight).findFirst().orElse(WEIGHT_STEPS.length - 1);
	}

	private static MutableComponent biomeName(String biome) {
		return Component.translatableWithFallback(Util.makeDescriptionId("biome", Identifier.parse(biome)), biome);
	}

	private static String modName(String namespace) {
		return Platform.INSTANCE.modName(namespace).orElse(namespace);
	}
}

package de.madbyte.finisterra.command;

import de.madbyte.finisterra.ServerTexts;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.config.BiomeTableModel;
import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.ServerConfig;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.FiniteNoiseSettings;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteeAccess;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner.Outcome;
import de.madbyte.finisterra.wrap.WorldWrap;
import de.madbyte.finisterra.wrap.WrapState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** {@code /finisterra info}: island, biomes and structures in one line each, warnings last. */
final class InfoReport {
	private static final String KEY = "commands.finisterra.info.";

	private InfoReport() {
	}

	static int send(CommandSourceStack source) {
		Optional<FiniteBiomeSource> found = FiniteBiomeSource.of(source.getServer());
		if (found.isEmpty()) {
			return FinisterraCommand.notFinite(source);
		}
		FiniteBiomeSource biomeSource = found.get();
		FiniteWorldSettings settings = biomeSource.settings();
		Optional<BiomeLayout> layout = biomeSource.layouts().current();
		boolean guaranteed = settings.guaranteeStructures() && VersionCompat.generatesStructures(source.getServer());
		List<Outcome> outcomes = guaranteed ? guaranteeOutcomes(source) : List.of();

		FinisterraCommand.sendSuccess(source, island(source, settings), false);
		layout.ifPresent(current -> FinisterraCommand.sendLine(source, biomes(current, biomeSource)));
		FinisterraCommand.sendLine(source, structures(guaranteed, outcomes));
		biomeRegions(biomeSource).ifPresent(line -> FinisterraCommand.sendLine(source, line));
		warnings(source, biomeSource, layout, outcomes).forEach(warning -> FinisterraCommand.sendLine(source, warning));
		return 1;
	}

	private static Component island(CommandSourceStack source, FiniteWorldSettings settings) {
		Component summary = ServerTexts.translatable(KEY + "island", settings.islandChunks(), settings.islandRoundness());
		Component details = ServerTexts.translatable(KEY + "island.details", settings.islandChunks() * 16, settings.oceanMarginChunks(),
				settings.worldChunks(), FiniteWorldSettings.deformationPercent(settings.outlineDeformation()));
		List<Component> values = new ArrayList<>(List.of(ChatLines.withDetails(summary, details)));
		WorldWrap.state(source.getServer()).ifPresent(state -> values.add(wrapping(state)));
		return ChatLines.line(ServerTexts.translatable(KEY + "label.island"), ChatFormatting.GREEN, values);
	}

	/** On or off; clicking suggests switching it. */
	private static Component wrapping(WrapState state) {
		boolean enabled = state.enabled();
		Component text = ServerTexts.translatable(KEY + "wrapping." + (enabled ? "on" : "off"))
				.withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
		Component withDetails = ChatLines.withDetails(text, ServerTexts.translatable(KEY + "wrapping.details"));
		return ChatLines.suggesting(withDetails, "/finisterra wrapping " + (enabled ? "off" : "on"));
	}

	private static Component biomes(BiomeLayout layout, FiniteBiomeSource biomeSource) {
		Component summary = ServerTexts.translatable(KEY + "biomes", layout.statistics().guaranteed(), layout.cellCounts().size());
		Component details = ServerTexts.translatable(KEY + "biomes.details", layout.cellSizeBlocks());
		List<Component> values = new ArrayList<>(List.of(ChatLines.suggesting(ChatLines.withDetails(summary, details), "/finisterra biomes")));
		if (biomeSource.singleBiome().isPresent()) {
			values.add(ServerTexts.translatable(KEY + "single_biome", ServerTexts.biomeName(biomeSource.settings().singleBiome())));
		}
		return ChatLines.line(ServerTexts.translatable(KEY + "label.biomes"), ChatFormatting.AQUA, values);
	}

	/** The guaranteed sets and their added starts. */
	private static Component structures(boolean guaranteed, List<Outcome> outcomes) {
		Component label = ServerTexts.translatable(KEY + "label.structures");
		if (!guaranteed) {
			return ChatLines.line(label, ChatFormatting.GOLD, List.of(ChatLines.muted(ServerTexts.translatable(KEY + "structures.off"))));
		}
		List<Outcome> possible = outcomes.stream().filter(Outcome::possible).toList();
		int added = possible.stream().mapToInt(Outcome::added).sum();
		String perSet = possible.stream()
				.map(outcome -> name(outcome.structureSet()) + (outcome.added() > 0 ? " +" + outcome.added() : ""))
				.collect(Collectors.joining(", "));
		Component summary = ServerTexts.translatable(KEY + "structures", possible.size(), added);
		Component details = ServerTexts.translatable(KEY + "structures.details", perSet);
		return ChatLines.line(label, ChatFormatting.GOLD, List.of(ChatLines.withDetails(summary, details)));
	}

	/** The mods behind the biomes: a Biolith region mixes several, a TerraBlender region is named after its mod. */
	private static Optional<Component> biomeRegions(FiniteBiomeSource biomeSource) {
		List<String> regions = biomeSource.biomeRegionIds();
		if (regions.isEmpty()) {
			return Optional.empty();
		}
		String mods = biomeSource.modRegionBiomeIds().stream()
				.map(BiomeTableModel::namespace)
				.distinct()
				.filter(namespace -> !namespace.equals(BiomeTableModel.VANILLA))
				.map(Platform.INSTANCE::namespaceName)
				.collect(Collectors.joining(", "));
		Component value = ChatLines.withDetails(Component.literal(mods), Component.literal(String.join(", ", regions)));
		return Optional.of(ChatLines.line(ServerTexts.translatable(KEY + "label.biome_regions"), ChatFormatting.LIGHT_PURPLE, List.of(value)));
	}

	private static List<Component> warnings(CommandSourceStack source, FiniteBiomeSource biomeSource, Optional<BiomeLayout> layout,
			List<Outcome> outcomes) {
		List<Component> warnings = new ArrayList<>();
		layout.ifPresent(current -> warnings.addAll(biomeWarnings(current, biomeSource)));
		warnings.addAll(structureWarnings(outcomes));
		warnings.addAll(worldWarnings(source, biomeSource));
		return warnings;
	}

	private static List<Component> biomeWarnings(BiomeLayout layout, FiniteBiomeSource biomeSource) {
		BiomeLayout.Statistics statistics = layout.statistics();
		List<Component> warnings = new ArrayList<>();
		if (statistics.unplaced() > 0) {
			warnings.add(warning("unplaced", statistics.unplaced()));
		}
		List<String> requiredWithoutTerrain = statistics.unfittingGuarantees().stream()
				.filter(biome -> biomeSource.settings().ruleFor(biome).tier() == BiomeTier.REQUIRED)
				.toList();
		if (!requiredWithoutTerrain.isEmpty()) {
			warnings.add(listWarning("required_missing", requiredWithoutTerrain.size(), ServerTexts.biomeNames(requiredWithoutTerrain)));
		}
		if (biomeSource.singleBiomeIgnored()) {
			warnings.add(warning("single_biome.ignored", biomeSource.settings().singleBiome()));
		}
		return warnings;
	}

	/** Sets that cannot get a start, as none of their biomes is on, and sets that found no place. */
	private static List<Component> structureWarnings(List<Outcome> outcomes) {
		List<String> withoutBiome = outcomes.stream().filter(outcome -> !outcome.possible()).map(Outcome::structureSet).toList();
		List<String> unsatisfied = outcomes.stream().filter(outcome -> outcome.possible() && !outcome.satisfied()).map(Outcome::structureSet).toList();
		List<Component> warnings = new ArrayList<>();
		if (!withoutBiome.isEmpty()) {
			warnings.add(listWarning("structures.no_biome", withoutBiome.size(), Component.literal(names(withoutBiome))));
		}
		if (!unsatisfied.isEmpty()) {
			warnings.add(listWarning("structures.missing", unsatisfied.size(), Component.literal(names(unsatisfied))));
		}
		return warnings;
	}

	private static List<Component> worldWarnings(CommandSourceStack source, FiniteBiomeSource biomeSource) {
		List<Component> warnings = new ArrayList<>();
		List<String> missingRegions = biomeSource.missingBiomeRegions();
		if (!missingRegions.isEmpty()) {
			warnings.add(ServerTexts.translatable(KEY + "biome_regions.missing", String.join(", ", missingRegions)).withStyle(ChatFormatting.RED));
		}
		Set<ClimateParameter> unreplaced = unreplacedClimate(source.getServer().overworld().getChunkSource().getGenerator());
		if (!unreplaced.isEmpty()) {
			warnings.add(warning("terrain_replaced", unreplaced.toString()));
		}
		if (biomeSource.usesAllBiomes()) {
			warnings.add(warning("all_biomes_disabled"));
		}
		List<String> corrections = ServerConfig.corrections();
		if (!corrections.isEmpty()) {
			warnings.add(listWarning("config_corrected", corrections.size(), Component.literal(String.join("\n", corrections))));
		}
		return warnings;
	}

	private static List<Outcome> guaranteeOutcomes(CommandSourceStack source) {
		return ((StructureGuaranteeAccess) source.getServer().overworld().getChunkSource().getGeneratorState()).finisterra$guaranteeOutcomes();
	}

	private static Set<ClimateParameter> unreplacedClimate(ChunkGenerator generator) {
		return generator instanceof NoiseBasedChunkGenerator noise ? FiniteNoiseSettings.unreplacedClimate(noise.generatorSettings().value()) : Set.of();
	}

	private static Component warning(String key, Object... args) {
		return ServerTexts.translatable(KEY + key, args).withStyle(ChatFormatting.YELLOW);
	}

	/** A short warning with the number of affected entries, which it lists on hover. */
	private static Component listWarning(String key, int count, Component list) {
		return ChatLines.withDetails(warning(key, count), list);
	}

	/** Structure sets have no translated names; their ids are readable enough, vanilla ones without the namespace. */
	private static String names(List<String> sets) {
		return sets.stream().map(InfoReport::name).collect(Collectors.joining(", "));
	}

	private static String name(String set) {
		return set.startsWith("minecraft:") ? set.substring("minecraft:".length()) : set;
	}
}

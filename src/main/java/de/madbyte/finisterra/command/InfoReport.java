package de.madbyte.finisterra.command;

import de.madbyte.finisterra.ServerTexts;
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
		Optional<FiniteBiomeSource> biomeSource = FinisterraCommand.finiteBiomeSource(source);
		if (biomeSource.isEmpty()) {
			return FinisterraCommand.notFinite(source);
		}
		FiniteWorldSettings settings = biomeSource.get().settings();
		List<Component> warnings = new ArrayList<>();
		FinisterraCommand.sendSuccess(source, island(source, settings), false);
		biomeSource.get().layouts().current()
				.ifPresent(layout -> FinisterraCommand.sendLine(source, biomes(layout, biomeSource.get(), warnings)));
		FinisterraCommand.sendLine(source, structures(source, settings, warnings));
		List<String> regions = biomeSource.get().biomeRegionIds();
		if (!regions.isEmpty()) {
			// The mods behind the biomes: a Biolith region mixes several, a TerraBlender region is named after its mod.
			String mods = biomeSource.get().modRegionBiomeIds().stream().map(BiomeTableModel::namespace).distinct()
					.filter(namespace -> !namespace.equals(BiomeTableModel.VANILLA))
					.map(namespace -> Platform.INSTANCE.modName(namespace).orElse(namespace))
					.collect(Collectors.joining(", "));
			FinisterraCommand.sendLine(source, ChatLines.line(ServerTexts.translatable(KEY + "label.biome_regions"), ChatFormatting.LIGHT_PURPLE,
					List.of(ChatLines.withDetails(Component.literal(mods), Component.literal(String.join(", ", regions))))));
		}
		List<String> missingRegions = biomeSource.get().missingBiomeRegions();
		if (!missingRegions.isEmpty()) {
			warnings.add(ServerTexts.translatable(KEY + "biome_regions.missing", String.join(", ", missingRegions)).withStyle(ChatFormatting.RED));
		}
		Set<ClimateParameter> unreplaced = unreplacedClimate(source.getServer().overworld().getChunkSource().getGenerator());
		if (!unreplaced.isEmpty()) {
			warnings.add(warning("terrain_replaced", unreplaced.toString()));
		}
		if (biomeSource.get().usesAllBiomes()) {
			warnings.add(warning("all_biomes_disabled"));
		}
		List<String> corrections = ServerConfig.corrections();
		if (!corrections.isEmpty()) {
			warnings.add(listWarning("config_corrected", corrections.size(), Component.literal(String.join("\n", corrections))));
		}
		warnings.forEach(warning -> FinisterraCommand.sendLine(source, warning));
		return 1;
	}

	private static Component island(CommandSourceStack source, FiniteWorldSettings settings) {
		List<Component> values = new ArrayList<>();
		values.add(ChatLines.withDetails(ServerTexts.translatable(KEY + "island", settings.islandChunks(), settings.islandRoundness()),
				ServerTexts.translatable(KEY + "island.details", settings.islandChunks() * 16, settings.oceanMarginChunks(), settings.worldChunks(),
						settings.outlineDeformation())));
		WorldWrap.state(source.getServer()).ifPresent(state -> values.add(wrapping(state)));
		return ChatLines.line(ServerTexts.translatable(KEY + "label.island"), ChatFormatting.GREEN, values);
	}

	/** On or off; clicking suggests switching it. */
	private static Component wrapping(WrapState state) {
		String onOff = state.enabled() ? "on" : "off";
		Component text = ServerTexts.translatable(KEY + "wrapping." + onOff).withStyle(state.enabled() ? ChatFormatting.GREEN : ChatFormatting.RED);
		return ChatLines.suggesting(ChatLines.withDetails(text, ServerTexts.translatable(KEY + "wrapping.details")),
				"/finisterra wrapping " + (state.enabled() ? "off" : "on"));
	}

	private static Component biomes(BiomeLayout layout, FiniteBiomeSource biomeSource, List<Component> warnings) {
		FiniteWorldSettings settings = biomeSource.settings();
		if (layout.unplacedCount() > 0) {
			warnings.add(warning("unplaced", layout.unplacedCount()));
		}
		List<String> requiredWithoutTerrain = layout.unfittingGuarantees().stream()
				.filter(biome -> settings.ruleFor(biome).tier() == BiomeTier.REQUIRED)
				.toList();
		if (!requiredWithoutTerrain.isEmpty()) {
			warnings.add(listWarning("required_missing", requiredWithoutTerrain.size(), ServerTexts.biomeNames(requiredWithoutTerrain)));
		}
		Component biomes = ChatLines.suggesting(ChatLines.withDetails(
				ServerTexts.translatable(KEY + "biomes", layout.guaranteedCount(), layout.cellCounts().size()),
				ServerTexts.translatable(KEY + "biomes.details", layout.cellSizeBlocks())), "/finisterra biomes");
		List<Component> values = new ArrayList<>(List.of(biomes));
		if (biomeSource.singleBiome().isPresent()) {
			values.add(ServerTexts.translatable(KEY + "single_biome", ServerTexts.biomeName(settings.singleBiome())));
		} else if (biomeSource.singleBiomeIgnored()) {
			warnings.add(warning("single_biome.ignored", settings.singleBiome()));
		}
		return ChatLines.line(ServerTexts.translatable(KEY + "label.biomes"), ChatFormatting.AQUA, values);
	}

	/** The guaranteed sets and their added starts; sets that cannot or did not get a start go to the warnings. */
	private static Component structures(CommandSourceStack source, FiniteWorldSettings settings, List<Component> warnings) {
		Component label = ServerTexts.translatable(KEY + "label.structures");
		if (!settings.guaranteeStructures()) {
			return ChatLines.line(label, ChatFormatting.GOLD, List.of(ChatLines.muted(ServerTexts.translatable(KEY + "structures.off"))));
		}
		List<Outcome> outcomes = ((StructureGuaranteeAccess) source.getServer().overworld().getChunkSource().getGeneratorState())
				.finisterra$guaranteeOutcomes();
		List<Outcome> possible = outcomes.stream().filter(Outcome::possible).toList();
		List<String> withoutBiome = outcomes.stream().filter(outcome -> !outcome.possible()).map(Outcome::structureSet).toList();
		List<String> unsatisfied = possible.stream().filter(outcome -> !outcome.satisfied()).map(Outcome::structureSet).toList();
		if (!withoutBiome.isEmpty()) {
			warnings.add(listWarning("structures.no_biome", withoutBiome.size(), Component.literal(names(withoutBiome))));
		}
		if (!unsatisfied.isEmpty()) {
			warnings.add(listWarning("structures.missing", unsatisfied.size(), Component.literal(names(unsatisfied))));
		}
		String details = possible.stream()
				.map(outcome -> names(List.of(outcome.structureSet())) + (outcome.added() > 0 ? " +" + outcome.added() : ""))
				.collect(Collectors.joining(", "));
		Component summary = ChatLines.withDetails(
				ServerTexts.translatable(KEY + "structures", possible.size(), possible.stream().mapToInt(Outcome::added).sum()),
				ServerTexts.translatable(KEY + "structures.details", details));
		return ChatLines.line(label, ChatFormatting.GOLD, List.of(summary));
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
		return sets.stream().map(set -> set.startsWith("minecraft:") ? set.substring("minecraft:".length()) : set).collect(Collectors.joining(", "));
	}
}

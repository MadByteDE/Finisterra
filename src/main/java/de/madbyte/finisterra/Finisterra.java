package de.madbyte.finisterra;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.ServerConfig;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.FiniteNoiseSettings;
import de.madbyte.finisterra.worldgen.PreviewExport;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.wrap.WorldWrap;
import de.madbyte.finisterra.wrap.WrapState;

import java.util.List;
import java.util.Set;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entry point. The loader packages register the worldgen objects and forward the server events to the handlers here. */
public final class Finisterra {
	public static final String MOD_ID = "finisterra";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private Finisterra() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public static void onServerStarted(MinecraftServer server) {
		ChunkGenerator generator = server.overworld().getChunkSource().getGenerator();
		FiniteBiomeSource.of(server).ifPresent(source -> {
			FiniteWorldSettings settings = source.settings();
			LOGGER.info("Finite world active: {}", settings);
			ServerConfig.completeBiomeRules(source.biomeIds());
			if (!source.biomeRegionIds().isEmpty()) {
				LOGGER.info("Biome regions of mods: {}", source.biomeRegionIds());
			}
			if (!source.missingBiomeRegions().isEmpty()) {
				LOGGER.warn("This world was created with biome regions whose mods are missing now: {}. Its biome layout has changed, so new "
						+ "chunks will not match the existing ones. Install the mods again to continue the world as it was.",
						source.missingBiomeRegions());
			}
			warnIfTerrainIsReplaced(generator);
			WorldWrap.onServerStarted(server, settings);
			if (WorldWrap.state(server).map(WrapState::enabled).orElse(false)) {
				warnIfMarginNarrowerThanViewDistance(settings, server.getPlayerList().getViewDistance());
			}
			PreviewExport.runIfRequested(server, source);
		});
	}

	/** Tells those who decide on the world about missing biome mods and required biomes without fitting terrain. */
	public static void onPlayerJoin(ServerPlayer player, MinecraftServer server) {
		if (!(server.overworld().getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource source)
				|| !ChatMessages.decidesOnTheWorld(player, server)) {
			return;
		}
		if (!source.missingBiomeRegions().isEmpty()) {
			ChatMessages.sendNotice(player, ServerTexts.translatable("finisterra.biome_regions.missing", String.join(", ", source.missingBiomeRegions())));
		}
		source.layouts().current().ifPresent(layout -> {
			List<String> missing = layout.statistics().unfittingGuarantees().stream()
					.filter(biome -> source.settings().ruleFor(biome).tier() == BiomeTier.REQUIRED)
					.toList();
			if (!missing.isEmpty()) {
				ChatMessages.sendNotice(player, ServerTexts.translatable("finisterra.required_biomes.missing", ServerTexts.biomeNames(missing)));
			}
		});
	}

	private static void warnIfTerrainIsReplaced(ChunkGenerator generator) {
		if (generator instanceof NoiseBasedChunkGenerator noise) {
			Set<ClimateParameter> missing = FiniteNoiseSettings.unreplacedClimate(noise.generatorSettings().value());
			if (!missing.isEmpty()) {
				LOGGER.warn("The overworld terrain does not use the vanilla functions for {}, probably because another mod replaced it. "
						+ "The island shape and the biome layout cannot apply to them.", missing);
			}
			List<String> missingFunctions = FiniteNoiseSettings.missingTerrainFunctions(noise.generatorSettings().value());
			if (!missingFunctions.isEmpty()) {
				LOGGER.warn("The overworld terrain does not use the vanilla functions {}; the island's coast, surface estimate or cave roof "
						+ "may skip them", missingFunctions);
			}
		}
	}

	private static void warnIfMarginNarrowerThanViewDistance(FiniteWorldSettings settings, int viewDistance) {
		if (settings.oceanMarginChunks() < viewDistance) {
			LOGGER.warn("The ocean margin ({} chunks) is narrower than the view distance ({} chunks): land on the opposite side may pop "
					+ "into view after wrapping", settings.oceanMarginChunks(), viewDistance);
		}
	}
}

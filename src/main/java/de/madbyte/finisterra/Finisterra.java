package de.madbyte.finisterra;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.FiniteNoiseSettings;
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
		FiniteBiomeSource.settingsOf(generator).ifPresent(settings -> {
			LOGGER.info("Finite world active: {}", settings);
			warnIfTerrainIsReplaced(generator);
			WorldWrap.onServerStarted(server, settings);
			if (WorldWrap.state(server).map(WrapState::enabled).orElse(false)) {
				warnIfMarginNarrowerThanViewDistance(settings, server.getPlayerList().getViewDistance());
			}
		});
	}

	/** Tells those who decide on the world about required biomes that found no fitting terrain on the island. */
	public static void onPlayerJoin(ServerPlayer player, MinecraftServer server) {
		if (!(server.overworld().getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource source)
				|| !ChatMessages.decidesOnTheWorld(player, server)) {
			return;
		}
		source.layouts().current().ifPresent(layout -> {
			List<String> missing = layout.unfittingGuarantees().stream()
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
		}
	}

	private static void warnIfMarginNarrowerThanViewDistance(FiniteWorldSettings settings, int viewDistance) {
		if (settings.oceanMarginChunks() < viewDistance) {
			LOGGER.warn("The ocean margin ({} chunks) is narrower than the view distance ({} chunks): land on the opposite side may pop "
					+ "into view after wrapping", settings.oceanMarginChunks(), viewDistance);
		}
	}
}

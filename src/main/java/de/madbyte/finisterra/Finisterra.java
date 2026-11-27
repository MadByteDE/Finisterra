package de.madbyte.finisterra;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.wrap.WorldWrap;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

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
		FiniteBiomeSource.settingsOf(server.overworld().getChunkSource().getGenerator()).ifPresent(settings -> {
			LOGGER.info("Finite world active: {}", settings);
			WorldWrap.onServerStarted(server, settings);
		});
	}
}

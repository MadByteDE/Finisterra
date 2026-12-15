package de.madbyte.finisterra.fabric;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.command.FinisterraCommand;
import de.madbyte.finisterra.config.Profile;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.wrap.WorldWrap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

//? if >=26.1
import de.madbyte.finisterra.wrap.BorderChunkPreloader;

/** Fabric entry point: registers the common objects and forwards the server events. */
public final class FinisterraFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.BIOME_SOURCE, FiniteBiomeSource.ID, FiniteBiomeSource.CODEC);
		DynamicRegistries.register(Profiles.REGISTRY, Profile.CODEC);
		//? if >=26.1 {
		Registry.register(BuiltInRegistries.TICKET_TYPE, BorderChunkPreloader.TICKET_ID, BorderChunkPreloader.TICKET);
		Registry.register(BuiltInRegistries.TICKET_TYPE, BorderChunkPreloader.SIMULATION_TICKET_ID, BorderChunkPreloader.SIMULATION_TICKET);
		//?}
		FabricPlatform.registerAttachments();
		ServerLifecycleEvents.SERVER_STARTED.register(Finisterra::onServerStarted);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Finisterra.onPlayerJoin(handler.getPlayer(), server));
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> FinisterraCommand.register(dispatcher));
		//? if >=26.1 {
		ServerTickEvents.END_LEVEL_TICK.register(WorldWrap::onLevelTick);
		//?} else {
		/*ServerTickEvents.END_WORLD_TICK.register(WorldWrap::onLevelTick);
		*///?}
	}
}

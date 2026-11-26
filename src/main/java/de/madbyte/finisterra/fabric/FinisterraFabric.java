package de.madbyte.finisterra.fabric;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Fabric entry point: registers the common objects and forwards the server events. */
public final class FinisterraFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.BIOME_SOURCE, FiniteBiomeSource.ID, FiniteBiomeSource.CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(Finisterra::onServerStarted);
	}
}

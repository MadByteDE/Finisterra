package de.madbyte.finisterra.neoforge;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import net.minecraft.core.registries.Registries;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** NeoForge entry point: registers the common objects and forwards the server events. */
@Mod(Finisterra.MOD_ID)
public final class FinisterraNeoForge {
	public FinisterraNeoForge(IEventBus modBus) {
		modBus.addListener(FinisterraNeoForge::register);
		NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> Finisterra.onServerStarted(event.getServer()));
	}

	private static void register(RegisterEvent event) {
		event.register(Registries.BIOME_SOURCE, FiniteBiomeSource.ID, () -> FiniteBiomeSource.CODEC);
	}
}

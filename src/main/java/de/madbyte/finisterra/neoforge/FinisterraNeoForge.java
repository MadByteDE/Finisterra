package de.madbyte.finisterra.neoforge;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.command.FinisterraCommand;
import de.madbyte.finisterra.config.Profile;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.wrap.WorldWrap;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

//? if >=26.1 {
import de.madbyte.finisterra.wrap.BorderChunkPreloader;
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent;
//?} else
/*import net.neoforged.neoforge.registries.DataPackRegistryEvent;*/

/** NeoForge entry point: registers the common objects and forwards the server events. */
@Mod(Finisterra.MOD_ID)
public final class FinisterraNeoForge {
	public FinisterraNeoForge(IEventBus modBus) {
		modBus.addListener(FinisterraNeoForge::register);
		//? if >=26.1 {
		modBus.addListener((NewDatapackRegistryEvent event) -> event.worldRegistry(Profiles.REGISTRY, Profile.CODEC));
		//?} else
		/*modBus.addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry(Profiles.REGISTRY, Profile.CODEC));*/
		NeoForgePlatform.ATTACHMENT_TYPES.register(modBus);
		NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> Finisterra.onServerStarted(event.getServer()));
		NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				Finisterra.onPlayerJoin(player, player.level().getServer());
			}
		});
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> FinisterraCommand.register(event.getDispatcher()));
		NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
			if (event.getLevel() instanceof ServerLevel level) {
				WorldWrap.onLevelTick(level);
			}
		});
	}

	private static void register(RegisterEvent event) {
		event.register(Registries.BIOME_SOURCE, FiniteBiomeSource.ID, () -> FiniteBiomeSource.CODEC);
		//? if >=26.1 {
		event.register(Registries.TICKET_TYPE, BorderChunkPreloader.TICKET_ID, () -> BorderChunkPreloader.TICKET);
		event.register(Registries.TICKET_TYPE, BorderChunkPreloader.SIMULATION_TICKET_ID, () -> BorderChunkPreloader.SIMULATION_TICKET);
		//?}
	}
}

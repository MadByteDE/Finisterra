package de.madbyte.finisterra.wrap;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.world.WorldBounds;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

//? if <26.1
/*import java.util.Comparator;*/

/**
 * Keeps the chunks on the opposite side loaded while a player is close to an edge, so that wrapping does not wait for chunk generation,
 * and ticking within the simulation distance, so that minecarts and boats keep moving after they wrap.
 */
public final class BorderChunkPreloader {
	public static final Identifier TICKET_ID = Finisterra.id("wrap_preload");
	public static final Identifier SIMULATION_TICKET_ID = Finisterra.id("wrap_simulation");
	static final int INTERVAL_TICKS = 20;
	/** Outlives the refresh interval, so that tickets never lapse while a player stays near the edge. */
	//? if >=26.1 {
	public static final TicketType TICKET = new TicketType(INTERVAL_TICKS * 2L, TicketType.FLAG_LOADING);
	public static final TicketType SIMULATION_TICKET = new TicketType(INTERVAL_TICKS * 2L, TicketType.FLAG_SIMULATION);
	//?} else {
	/*public static final TicketType<ChunkPos> TICKET = TicketType.create(TICKET_ID.toString(), Comparator.comparingLong(ChunkPos::toLong),
			INTERVAL_TICKS * 2);
	*///?}
	private static final int EXTRA_DISTANCE_CHUNKS = 2;
	/** A ticket of radius r lets entities tick up to r - 2 chunks away, like a player's simulation distance. */
	private static final int ENTITY_TICKING_MARGIN = 2;

	private BorderChunkPreloader() {
	}

	static void preloadAroundPlayers(ServerLevel level, WorldBounds bounds) {
		int viewDistance = level.getServer().getPlayerList().getViewDistance();
		//? if >=26.1
		int simulationRadius = level.getServer().getPlayerList().getSimulationDistance() + ENTITY_TICKING_MARGIN;
		double preloadDistance = (viewDistance + EXTRA_DISTANCE_CHUNKS) * 16.0;
		for (ServerPlayer player : level.players()) {
			for (WorldBounds.Position target : bounds.oppositePositionsNear(player.getX(), player.getZ(), preloadDistance)) {
				BlockPos position = BlockPos.containing(target.x(), player.getY(), target.z());
				//? if >=26.1 {
				level.getChunkSource().addTicketWithRadius(TICKET, ChunkPos.containing(position), viewDistance);
				level.getChunkSource().addTicketWithRadius(SIMULATION_TICKET, ChunkPos.containing(position), simulationRadius);
				//?} else {
				/*ChunkPos chunk = new ChunkPos(position);
				level.getChunkSource().addRegionTicket(TICKET, chunk, viewDistance, chunk);
				*///?}
			}
		}
	}
}

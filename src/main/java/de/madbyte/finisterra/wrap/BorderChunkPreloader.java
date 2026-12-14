package de.madbyte.finisterra.wrap;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.world.WorldBounds;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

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
	/** The landing area loads ahead; the rest of the view loads after the wrap, as after a teleport. */
	private static final int MAX_RADIUS = 8;
	/** While a player moves away from the edge or along it: nothing to wrap into soon, so only the closest chunks. */
	private static final int PASSING_RADIUS = 2;
	/** Moving fewer blocks between two refreshes counts as staying, e.g. building at the edge. */
	private static final double STAYING_BLOCKS = 4.0;
	/** Where each player was at the previous refresh. */
	private static final Map<ServerPlayer, Vec3> LAST_POSITIONS = new WeakHashMap<>();
	/** A ticket of radius r lets entities tick up to r - 2 chunks away, like a player's simulation distance. */
	private static final int ENTITY_TICKING_MARGIN = 2;

	private BorderChunkPreloader() {
	}

	static void preloadAroundPlayers(ServerLevel level, WorldBounds bounds) {
		int viewDistance = level.getServer().getPlayerList().getViewDistance();
		//? if >=26.1
		int simulationRadius = level.getServer().getPlayerList().getSimulationDistance() + ENTITY_TICKING_MARGIN;
		int maxRadius = Math.min(viewDistance, MAX_RADIUS);
		double preloadDistance = (maxRadius + EXTRA_DISTANCE_CHUNKS) * 16.0;
		for (ServerPlayer player : level.players()) {
			Vec3 previous = LAST_POSITIONS.put(player, player.position());
			for (WorldBounds.Position target : bounds.oppositePositionsNear(player.getX(), player.getZ(), preloadDistance)) {
				int radius = radius(bounds, player, previous, target, maxRadius);
				// Ahead of the landing point, as the player moves on inwards after the wrap; the landing point stays where entities tick.
				double shift = Math.max(0, radius - ENTITY_TICKING_MARGIN - 1) * 16.0;
				double centerX = target.x() + Math.signum(player.getX() - target.x()) * shift;
				double centerZ = target.z() + Math.signum(player.getZ() - target.z()) * shift;
				BlockPos position = BlockPos.containing(centerX, player.getY(), centerZ);
				//? if >=26.1 {
				level.getChunkSource().addTicketWithRadius(TICKET, ChunkPos.containing(position), radius);
				level.getChunkSource().addTicketWithRadius(SIMULATION_TICKET, ChunkPos.containing(position), Math.min(simulationRadius, radius));
				//?} else {
				/*ChunkPos chunk = new ChunkPos(position);
				level.getChunkSource().addRegionTicket(TICKET, chunk, radius, chunk);
				*///?}
			}
		}
	}

	/**
	 * Grows by a chunk for every chunk closer to the edge, up to the maximum, while the player approaches the edge or stays:
	 * loading the whole view on the opposite side at once held up the loading around the player for seconds, above all on
	 * 1.21.1. Right after a wrap the player is close to the edge again, and a full ticket would finish the chunks left
	 * behind before those ahead.
	 */
	private static int radius(WorldBounds bounds, ServerPlayer player, @Nullable Vec3 previous, WorldBounds.Position target, int maxRadius) {
		double distance = edgeDistance(bounds, player.getX(), player.getZ(), player, target);
		int chunksToEdge = Math.max(0, (int) (distance / 16.0));
		int radius = Math.clamp(maxRadius + EXTRA_DISTANCE_CHUNKS - chunksToEdge, 1, maxRadius);
		if (previous == null || previous.distanceTo(player.position()) < STAYING_BLOCKS) {
			return radius;
		}
		boolean approaching = distance < edgeDistance(bounds, previous.x, previous.z, player, target);
		return approaching ? radius : Math.min(radius, PASSING_RADIUS);
	}

	/** Distance from x, z to the edge (or the corner) the target lies beyond. */
	private static double edgeDistance(WorldBounds bounds, double x, double z, ServerPlayer player, WorldBounds.Position target) {
		double distance = 0.0;
		if (target.x() != player.getX()) {
			distance = Math.max(distance, bounds.halfSize() - Math.abs(x));
		}
		if (target.z() != player.getZ()) {
			distance = Math.max(distance, bounds.halfSize() - Math.abs(z));
		}
		return distance;
	}
}

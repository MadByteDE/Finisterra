package de.madbyte.finisterra.wrap;

import de.madbyte.finisterra.ChatMessages;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.world.WorldBounds;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Marks the seam with a thin curtain of particles, plain packets that vanilla clients see too. Players approaching fast (elytra) see
 * it earlier and in larger particles.
 */
final class SeamCurtain {
	static final int INTERVAL_TICKS = 2;
	private static final double NEAR_DISTANCE = 24.0;
	/** Beyond this, clients would skip the particles unless told otherwise. */
	private static final double CLIENT_PARTICLE_RANGE = 32.0;
	private static final double MAX_DISTANCE = 96.0;
	/** In ticks of the player's approach speed. */
	private static final double LEAD_TICKS = 60.0;
	private static final ParticleOptions NEAR = VersionCompat.dust(ChatMessages.LOGO_LIGHT, ChatMessages.LOGO_DARK, 1.5F);
	private static final ParticleOptions FAR = VersionCompat.dust(ChatMessages.LOGO_LIGHT, ChatMessages.LOGO_DARK, 4.0F);
	private static final int PARTICLES_PER_INTERVAL = 6;
	private static final double SPREAD_ALONG = 8.0;
	private static final double SPREAD_UP = 4.0;

	private SeamCurtain() {
	}

	static void showToPlayersNearby(ServerLevel level, WorldBounds bounds) {
		for (ServerPlayer player : level.players()) {
			Vec3 movement = player.getKnownMovement();
			double edgeX = Math.copySign(bounds.halfSize(), player.getX());
			double edgeZ = Math.copySign(bounds.halfSize(), player.getZ());
			double distanceX = Math.abs(edgeX - player.getX());
			double distanceZ = Math.abs(edgeZ - player.getZ());
			if (distanceX < visibleDistance(movement.x * Math.signum(edgeX))) {
				show(level, player, distanceX, new Vec3(edgeX, player.getEyeY(), player.getZ()), new Vec3(0.0, SPREAD_UP, SPREAD_ALONG));
			}
			if (distanceZ < visibleDistance(movement.z * Math.signum(edgeZ))) {
				show(level, player, distanceZ, new Vec3(player.getX(), player.getEyeY(), edgeZ), new Vec3(SPREAD_ALONG, SPREAD_UP, 0.0));
			}
		}
	}

	/** {@code approachSpeed} in blocks per tick, negative when moving away. */
	private static double visibleDistance(double approachSpeed) {
		return Math.clamp(approachSpeed * LEAD_TICKS, NEAR_DISTANCE, MAX_DISTANCE);
	}

	private static void show(ServerLevel level, ServerPlayer player, double distance, Vec3 center, Vec3 spread) {
		boolean farAway = distance >= CLIENT_PARTICLE_RANGE;
		VersionCompat.sendParticles(level, player, farAway ? FAR : NEAR, farAway, center, PARTICLES_PER_INTERVAL, spread);
	}
}

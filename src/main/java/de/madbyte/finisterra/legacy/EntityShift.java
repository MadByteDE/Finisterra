package de.madbyte.finisterra.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.phys.Vec3;

/** The wrap's teleport on 1.21.1, see {@code EntityWrapper}. */
public final class EntityShift {
	private EntityShift() {
	}

	public static void shift(ServerLevel level, Entity entity, Vec3 offset, boolean acrossSeam) {
		double x = entity.getX() + offset.x;
		double y = entity.getY() + offset.y;
		double z = entity.getZ() + offset.z;
		if (entity instanceof ServerPlayer player) {
			// Absolute target; the relative flags only make the client keep rotation and velocity.
			player.teleportTo(level, x, y, z, RelativeMovement.ALL, player.getYRot(), player.getXRot());
		} else if (acrossSeam && level.isPositionEntityTicking(entity.blockPosition()) && level.isPositionEntityTicking(BlockPos.containing(x, y, z))) {
			// Clients only glide a teleported entity while it ticks, so it is sent to them anew at its new place, see docs/agents/wrap.md.
			List<Entity> resent = new ArrayList<>(List.of(entity));
			entity.getPassengers().stream().filter(passenger -> !(passenger instanceof ServerPlayer)).forEach(resent::add);
			resent.forEach(level.getChunkSource()::removeEntity);
			entity.teleportTo(level, x, y, z, Set.of(), entity.getYRot(), entity.getXRot());
			for (Entity passenger : entity.getPassengers()) {
				if (passenger instanceof ServerPlayer rider) {
					level.getChunkSource().move(rider);
				}
			}
			resent.forEach(level.getChunkSource()::addEntity);
		} else {
			entity.teleportTo(level, x, y, z, Set.of(), entity.getYRot(), entity.getXRot());
		}
	}
}

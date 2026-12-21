package de.madbyte.finisterra.wrap;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.world.WorldBounds;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

//? if >=26.1 {
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.portal.TeleportTransition;
//?} else
/*import de.madbyte.finisterra.legacy.EntityShift;*/

/** Moves entities that left the world to the opposite side. */
final class EntityWrapper {
	/** How far mobs and leashed entities land inside the opposite edge, so they do not wrap straight back. */
	private static final double LANDING_EDGE_DISTANCE = 1.0;
	/** Most entities a wrap takes along on leashes, chains included. */
	private static final int MAX_LEASHED = 32;
	/** How far an entity that is held at the seam stays inside the world. */
	private static final double HOLD_BACK_DISTANCE = 0.05;
	/** How many blocks up or down the landing spot on the opposite side may move to find room. */
	private static final int LANDING_SEARCH_BLOCKS = 3;
	/** Entities that other mods move themselves, which a teleport would tear apart. */
	private static final TagKey<EntityType<?>> NO_WRAP = TagKey.create(Registries.ENTITY_TYPE, Finisterra.id("no_wrap"));
	//? if >=26.1 {
	private static final int TRACKING_REFRESH_TICKS = 60;
	/** Players who wrapped recently, until when the tracker checks every tick what they see. */
	private static final Map<ServerPlayer, Long> TRACKING_REFRESH = new WeakHashMap<>();
	//?}

	private EntityWrapper() {
	}

	static void wrapEntitiesOutside(ServerLevel level, WorldBounds bounds) {
		//? if >=26.1
		refreshTracking(level);
		// Collected first: teleporting moves entities between sections, which must not happen while iterating them.
		List<Entity> outside = new ArrayList<>();
		for (Entity entity : level.getAllEntities()) {
			if (!entity.isPassenger() && !bounds.contains(entity.getX(), entity.getZ()) && !VersionCompat.hasTypeTag(entity, NO_WRAP)) {
				outside.add(entity);
			}
		}
		for (Entity entity : outside) {
			if (bounds.contains(entity.getX(), entity.getZ())) {
				continue; // already taken along by its holder
			}
			if (isHeldOnLeash(entity)) {
				holdBack(level, entity, bounds);
			} else {
				wrap(level, entity, bounds);
			}
		}
	}

	/** Leashed entities never wrap on their own: their holder takes them along, otherwise the leash would snap. */
	private static boolean isHeldOnLeash(Entity entity) {
		return entity instanceof Leashable leashable && leashable.getLeashHolder() instanceof Entity holder && holder.level() == entity.level();
	}

	/**
	 * Leashed entities move along with their holder, down chains of leashes; otherwise they would stay behind and the leash
	 * would snap. They usually trail behind the holder, so after the same shift they would lie outside the opposite edge and
	 * wrap straight back. Keeping them just inside the world leaves them next to their holder instead.
	 */
	private static void wrap(ServerLevel level, Entity entity, WorldBounds bounds) {
		double edgeDistance = landsAwayFromEdge(entity) ? LANDING_EDGE_DISTANCE : 0.0;
		double seamX = bounds.clampInside(bounds.wrap(entity.getX()), edgeDistance);
		double seamZ = bounds.clampInside(bounds.wrap(entity.getZ()), edgeDistance);
		Vec3 seamOffset = new Vec3(seamX - entity.getX(), 0.0, seamZ - entity.getZ());
		Optional<Vec3> landing = landingOffset(level, entity, seamOffset);
		if (landing.isEmpty()) {
			holdBack(level, entity, bounds);
			return;
		}
		Vec3 offset = landing.get();
		Set<Entity> leashed = leashedTo(entity);
		shift(level, entity, offset, true);
		for (Entity leashedEntity : leashed) {
			if (!leashedEntity.isPassenger()) {
				double targetX = bounds.clampInside(leashedEntity.getX() + offset.x, LANDING_EDGE_DISTANCE);
				double targetZ = bounds.clampInside(leashedEntity.getZ() + offset.z, LANDING_EDGE_DISTANCE);
				Vec3 leashedOffset = new Vec3(targetX - leashedEntity.getX(), offset.y, targetZ - leashedEntity.getZ());
				landingOffset(level, leashedEntity, leashedOffset).ifPresent(free -> shift(level, leashedEntity, free, true));
			}
		}
	}

	/** Mobs wandering at the seam would wrap back and forth; with a player on board the wrap stays seamless. */
	private static boolean landsAwayFromEdge(Entity entity) {
		return entity instanceof Mob && entity.getSelfAndPassengers().noneMatch(Player.class::isInstance);
	}

	/** Everything on leashes held by the entity or its passengers, and down chains of leashes, collected before anything moves. */
	private static Set<Entity> leashedTo(Entity entity) {
		Set<Entity> leashed = new LinkedHashSet<>();
		List<Entity> holders = new ArrayList<>(entity.getSelfAndPassengers().toList());
		for (int next = 0; next < holders.size() && leashed.size() < MAX_LEASHED; next++) {
			for (Leashable leashable : VersionCompat.leashedTo(holders.get(next))) {
				if (leashable instanceof Entity leashedEntity && leashedEntity != entity && leashed.add(leashedEntity)) {
					holders.addAll(leashedEntity.getSelfAndPassengers().toList());
				}
			}
		}
		return leashed;
	}

	/**
	 * Caves and the sea floor do not continue across the seam, and players may build there: the offset, raised or lowered
	 * by a few blocks, at which the entity and its passengers fit on the opposite side. Empty if they fit nowhere. Chunks not
	 * loaded or still generating count as free.
	 */
	private static Optional<Vec3> landingOffset(ServerLevel level, Entity entity, Vec3 offset) {
		if (entity.noPhysics) {
			return Optional.of(offset);
		}
		for (int step = 0; step <= 2 * LANDING_SEARCH_BLOCKS; step++) {
			int up = (step + 1) / 2 * (step % 2 == 1 ? 1 : -1);
			Vec3 candidate = offset.add(0.0, up, 0.0);
			if (fits(level, entity, candidate)) {
				return Optional.of(candidate);
			}
		}
		return Optional.empty();
	}

	private static boolean fits(ServerLevel level, Entity entity, Vec3 offset) {
		return entity.getSelfAndPassengers().allMatch(part -> {
			AABB box = part.getBoundingBox().move(offset);
			// Blocks only: entities may overlap and push apart, and a ridden happy ghast is solid to the ghasts it takes along.
			return !chunksReady(level, box) || level.noBlockCollision(part, box);
		});
	}

	/**
	 * Whether the chunks a collision check reads (the box and one block around it) are ready: the check would wait for those
	 * still generating.
	 */
	private static boolean chunksReady(ServerLevel level, AABB box) {
		int minX = SectionPos.blockToSectionCoord(Mth.floor(box.minX) - 1);
		int maxX = SectionPos.blockToSectionCoord(Mth.floor(box.maxX) + 1);
		int minZ = SectionPos.blockToSectionCoord(Mth.floor(box.minZ) - 1);
		int maxZ = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ) + 1);
		for (int chunkX = minX; chunkX <= maxX; chunkX++) {
			for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
				if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Keeps the entity just inside the edge, as if the seam were a wall there, and stops its motion towards it. On a lagging
	 * server it may have moved further out, even down a hole; if the spot at the edge is blocked, it stays outside for now.
	 */
	private static void holdBack(ServerLevel level, Entity entity, WorldBounds bounds) {
		double x = bounds.clampInside(entity.getX(), HOLD_BACK_DISTANCE);
		double z = bounds.clampInside(entity.getZ(), HOLD_BACK_DISTANCE);
		Vec3 offset = new Vec3(x - entity.getX(), 0.0, z - entity.getZ());
		if (!fits(level, entity, offset)) {
			return;
		}
		Vec3 velocity = entity.getDeltaMovement();
		entity.setDeltaMovement(x == entity.getX() ? velocity.x : 0.0, velocity.y, z == entity.getZ() ? velocity.z : 0.0);
		shift(level, entity, offset, false);
	}

	/**
	 * A fully relative teleport only shifts the position, so rotation and velocity are kept on server and client. Vanilla
	 * moves the passengers along and keeps them mounted.
	 */
	private static void shift(ServerLevel level, Entity entity, Vec3 offset, boolean acrossSeam) {
		//? if >=26.1 {
		entity.teleport(new TeleportTransition(level, offset, Vec3.ZERO, 0.0F, 0.0F, Relative.ALL, TeleportTransition.DO_NOTHING));
		if (!acrossSeam) {
			return;
		}
		// Entities only show up once their chunk was sent, so right after the wrap the tracker hides other passengers or
		// leashed mobs and only shows them again when it checks anew, which it may not do for a while.
		long refreshUntil = level.getGameTime() + TRACKING_REFRESH_TICKS;
		entity.getSelfAndPassengers()
				.filter(ServerPlayer.class::isInstance)
				.forEach(player -> TRACKING_REFRESH.put((ServerPlayer) player, refreshUntil));
		//?} else {
		/*EntityShift.shift(level, entity, offset, acrossSeam);
		*///?}
	}

	//? if >=26.1 {
	private static void refreshTracking(ServerLevel level) {
		TRACKING_REFRESH.entrySet().removeIf(entry -> {
			ServerPlayer player = entry.getKey();
			if (player.level() == level) {
				level.getChunkSource().move(player);
			}
			return player.isRemoved() || level.getGameTime() >= entry.getValue();
		});
	}
	//?}
}

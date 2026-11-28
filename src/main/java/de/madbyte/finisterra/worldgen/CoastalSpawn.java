package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Spawn points on a beach, as if washed ashore: candidates around the shoreline in directions spread around the island,
 * of which {@link #pick} takes the first on land in a beach biome, preferably one without a steep slope nearby.
 * Sandbars just off the shore count as well.
 */
public final class CoastalSpawn {
	private static final int RAYS = 256;
	/** Land biomes reach this far over the water, so sandbars close to the shore can be beaches too. */
	private static final int SEAWARD_BLOCKS = 16;
	private static final int INLAND_BLOCKS = 32;
	/** Consecutive rays point far apart, all of them spread evenly around the island. */
	private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
	private static final double STEP_BLOCKS = 4.0;
	/** A beach with land this much higher 24 blocks from the middle of its chunk lies below a cliff or steep hillside. */
	private static final int MAX_RISE = 10;
	private static final int SLOPE_DISTANCE = 24;
	private static final int MAX_BEACHES = 64;

	/** The corner of a chunk with the smallest coordinates. */
	public record Point(int x, int z) {
	}

	/** The surface height of a column, as the world generator would build it. */
	@FunctionalInterface
	public interface Surface {
		int heightAt(int x, int z);
	}

	private CoastalSpawn() {
	}

	/**
	 * Ordered by preference, ray by ray, starting in a direction derived from the world seed, each ray from the sea inwards.
	 * Every candidate is the corner of its chunk with the smallest coordinates: vanilla searches the origin chunk for a
	 * safe block from there and usually takes the corner itself, so that is where the spawn really ends up.
	 */
	public static List<Point> candidates(IslandShape shape, long seed) {
		// SplittableRandom mixes the seed well; java.util.Random gives nearly the same first value for neighbouring seeds.
		double startAngle = new SplittableRandom(seed).nextDouble() * 2.0 * Math.PI;
		Set<Point> candidates = new LinkedHashSet<>();
		for (int i = 0; i < RAYS; i++) {
			double angle = startAngle + i * GOLDEN_ANGLE;
			double cos = Math.cos(angle);
			double sin = Math.sin(angle);
			double shore = shoreDistance(shape, cos, sin);
			for (double distance = shore + SEAWARD_BLOCKS; distance >= shore - INLAND_BLOCKS && distance > 0.0; distance -= STEP_BLOCKS) {
				int x = (int) Math.floor(distance * cos);
				int z = (int) Math.floor(distance * sin);
				candidates.add(new Point(Math.floorDiv(x, 16) * 16, Math.floorDiv(z, 16) * 16));
			}
		}
		return List.copyOf(candidates);
	}

	/**
	 * The first candidate on land in a beach biome without a steep slope nearby, or else the first one on land in a beach biome;
	 * empty if there is none.
	 */
	public static Optional<Point> pick(List<Point> candidates, Predicate<Point> isBeach, Surface surfaceHeight, int seaLevel) {
		List<Point> beaches = candidates.stream()
				.filter(point -> isBeach.test(point) && surfaceHeight.heightAt(point.x(), point.z()) > seaLevel)
				.limit(MAX_BEACHES)
				.toList();
		return beaches.stream().filter(point -> isGentle(point, surfaceHeight)).findFirst().or(() -> beaches.stream().findFirst());
	}

	/** Vanilla puts the spawn near the middle of the chunk. */
	private static boolean isGentle(Point point, Surface surfaceHeight) {
		int x = point.x() + 8;
		int z = point.z() + 8;
		int limit = surfaceHeight.heightAt(x, z) + MAX_RISE;
		return IntStream.of(-SLOPE_DISTANCE, SLOPE_DISTANCE)
				.allMatch(offset -> surfaceHeight.heightAt(x + offset, z) <= limit && surfaceHeight.heightAt(x, z + offset) <= limit);
	}

	/**
	 * Distance from the center to the first shoreline along the ray from the world edge inwards. Headlands and bays move the
	 * shore far off the outline, so a fixed distance to the outline would miss it.
	 */
	private static double shoreDistance(IslandShape shape, double cos, double sin) {
		double distance = shape.geometry().halfSize() / Math.max(Math.abs(cos), Math.abs(sin));
		while (distance > 0.0 && shape.shoreSeaShare(distance * cos, distance * sin) > 0.0) {
			distance -= STEP_BLOCKS;
		}
		return distance;
	}
}

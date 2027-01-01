package de.madbyte.finisterra.worldgen.biome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;

import org.jspecify.annotations.Nullable;

/**
 * The place of a biome that belongs into a hollow in the mountains, such as volcanoes. Details: docs/agents/biome-layout.md.
 *
 * @param biome biome id
 * @param x     center in world coordinates
 * @param z     likewise
 * @param floor ground height at the center, above the sea in blocks
 */
public record HollowSpot(String biome, double x, double z, double floor) {
	/** How far the biome reaches on flat ground, and how much the ground may differ from the floor at the center. */
	private static final double RADIUS = 40.0;
	private static final double RELIEF = 12.0;
	/** Of the floor, about y 100. */
	private static final double MIN_HEIGHT = 37.0;
	/** Within this radius the ground is nearly flat. */
	private static final double FLOOR_RADIUS = 8.0;
	private static final double FLOOR_RELIEF = 4.0;
	/** The ground has to rise by this much within {@link #WALL_REACH} in two thirds of the directions. */
	private static final double WALL_HEIGHT = 8.0;
	private static final double WALL_REACH = 96.0;
	private static final int DIRECTIONS = 16;
	private static final int MAX_OPEN_DIRECTIONS = 5;
	private static final double STEP = 4.0;
	private static final double SPACING = 200.0;
	private static final double BLOCKS_PER_ATTEMPT = 64.0;
	private static final long SEED_SALT = 0x701CA40L;

	/** One spot per biome while there are hollows; {@code height} gives the ground above the sea in blocks. */
	static List<HollowSpot> place(List<String> biomes, double halfSize, DoubleBinaryOperator height, long seed) {
		Random random = new Random(seed ^ SEED_SALT);
		List<String> order = new ArrayList<>(biomes);
		Collections.shuffle(order, random);
		List<HollowSpot> spots = new ArrayList<>();
		double attempts = 4.0 * halfSize * halfSize / BLOCKS_PER_ATTEMPT;
		for (int i = 0; i < attempts && spots.size() < order.size(); i++) {
			double[] middle = middleOfHollow(random.nextDouble(-halfSize, halfSize), random.nextDouble(-halfSize, halfSize), height);
			if (middle != null && middleOfHollow(middle[0], middle[1], height) != null
					&& spots.stream().noneMatch(spot -> spot.distance(middle[0], middle[1]) < SPACING)) {
				spots.add(new HollowSpot(order.get(spots.size()), middle[0], middle[1], height.applyAsDouble(middle[0], middle[1])));
			}
		}
		return spots;
	}

	/** The middle of the walls around a point; null if it does not lie in a hollow. */
	private static double @Nullable [] middleOfHollow(double x, double z, DoubleBinaryOperator height) {
		double floor = height.applyAsDouble(x, z);
		if (floor < MIN_HEIGHT) {
			return null;
		}
		double sumX = 0.0;
		double sumZ = 0.0;
		int open = 0;
		for (int i = 0; i < DIRECTIONS; i++) {
			double cos = Math.cos(2.0 * Math.PI * i / DIRECTIONS);
			double sin = Math.sin(2.0 * Math.PI * i / DIRECTIONS);
			double wall = FLOOR_RADIUS;
			while (wall < WALL_REACH && height.applyAsDouble(x + cos * wall, z + sin * wall) < floor + WALL_HEIGHT) {
				wall += STEP;
			}
			if (wall < WALL_REACH) {
				// Farther walls count less, so that valleys do not pull the middle along.
				sumX += cos * Math.min(wall, RADIUS);
				sumZ += sin * Math.min(wall, RADIUS);
			} else {
				open++;
			}
			boolean flat = Math.abs(height.applyAsDouble(x + cos * FLOOR_RADIUS, z + sin * FLOOR_RADIUS) - floor) <= FLOOR_RELIEF;
			if (!flat || open > MAX_OPEN_DIRECTIONS) {
				return null;
			}
		}
		return new double[] {x + sumX / (DIRECTIONS - open), z + sumZ / (DIRECTIONS - open)};
	}

	boolean isNear(double px, double pz) {
		return distance(px, pz) < RADIUS;
	}

	/** Allows less relief farther out, so that the outline follows the ground. */
	public boolean contains(double px, double pz, double height) {
		return Math.abs(height - floor) / RELIEF + Math.pow(distance(px, pz) / RADIUS, 2.0) <= 1.0;
	}

	private double distance(double px, double pz) {
		return Math.hypot(px - x, pz - z);
	}
}

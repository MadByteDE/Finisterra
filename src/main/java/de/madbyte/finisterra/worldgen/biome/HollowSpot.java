package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;

import org.jspecify.annotations.Nullable;

/**
 * The place of a biome that belongs into a hollow in the mountains, such as volcanoes. Details: docs/agents/biome-layout.md.
 *
 * @param biome  biome id
 * @param x      center in world coordinates
 * @param z      likewise
 * @param reach  how far the biome reaches in each of {@link #DIRECTIONS}, in blocks
 */
public record HollowSpot(String biome, double x, double z, double[] reach) {
	/** Where the ground stays within {@link #WALL_HEIGHT} of the floor; varies by {@link #IRREGULARITY}, so that no outline is round. */
	private static final double MAX_RADIUS = 36.0;
	private static final double IRREGULARITY = 0.35;
	/** Of the floor above the sea, about y 100. */
	private static final double MIN_HEIGHT = 37.0;
	/** Within this radius the floor may differ by {@link #FLOOR_RELIEF} from its center. */
	private static final double FLOOR_RADIUS = 8.0;
	private static final double FLOOR_RELIEF = 4.0;
	/** The ground has to rise by this much within {@link #WALL_REACH} in nearly all directions. */
	private static final double WALL_HEIGHT = 8.0;
	private static final double WALL_REACH = 96.0;
	private static final int DIRECTIONS = 16;
	private static final int MAX_OPEN_DIRECTIONS = 3;
	/** Farther walls count like this for the center, so that valleys do not pull it along. */
	private static final double CENTERING_REACH = 40.0;
	private static final double SPACING = 200.0;
	private static final double STEP = 8.0;
	private static final int STEPS_PER_CORNER = 4;
	private static final long SEED_SALT = 0x701CA40L;

	/** One spot per biome while there are hollows; {@code height} gives the ground above the sea in blocks. */
	static List<HollowSpot> place(List<String> biomes, double halfSize, DoubleBinaryOperator height, long seed) {
		List<HollowSpot> spots = new ArrayList<>();
		if (biomes.isEmpty()) {
			return spots;
		}
		Random random = new Random(seed ^ SEED_SALT);
		List<String> order = new ArrayList<>(biomes);
		Collections.shuffle(order, random);
		List<double[]> corners = new ArrayList<>();
		for (double x = -halfSize; x < halfSize; x += STEPS_PER_CORNER * STEP) {
			for (double z = -halfSize; z < halfSize; z += STEPS_PER_CORNER * STEP) {
				corners.add(new double[] {x, z});
			}
		}
		Collections.shuffle(corners, random);
		for (double[] corner : corners) {
			// The ground around a hollow is at least as high as its floor.
			if (height.applyAsDouble(corner[0], corner[1]) < MIN_HEIGHT
					|| spots.stream().anyMatch(spot -> Math.hypot(spot.x - corner[0], spot.z - corner[1]) < SPACING)) {
				continue;
			}
			double[] center = hollowNear(corner, height);
			if (center != null) {
				spots.add(new HollowSpot(order.get(spots.size()), center[0], center[1], reach(center[0], center[1], height, random)));
				if (spots.size() == order.size()) {
					break;
				}
			}
		}
		return spots;
	}

	private static double @Nullable [] hollowNear(double[] corner, DoubleBinaryOperator height) {
		for (int i = 0; i < STEPS_PER_CORNER * STEPS_PER_CORNER; i++) {
			double[] center = centerOfHollow(corner[0] + STEP * (i % STEPS_PER_CORNER), corner[1] + STEP * (i / STEPS_PER_CORNER), height);
			if (center != null && centerOfHollow(center[0], center[1], height) != null) {
				return center;
			}
		}
		return null;
	}

	/** The middle between the walls around a point; null if it does not lie in a hollow. */
	private static double @Nullable [] centerOfHollow(double x, double z, DoubleBinaryOperator height) {
		double floor = height.applyAsDouble(x, z);
		double[] center = {x, z};
		int open = 0;
		for (int i = 0; i < DIRECTIONS; i++) {
			double cos = Math.cos(angle(i));
			double sin = Math.sin(angle(i));
			double wall = FLOOR_RADIUS;
			while (wall < WALL_REACH && height.applyAsDouble(x + cos * wall, z + sin * wall) < floor + WALL_HEIGHT) {
				wall += STEP / 2.0;
			}
			open += wall < WALL_REACH ? 0 : 1;
			boolean flat = Math.abs(height.applyAsDouble(x + cos * FLOOR_RADIUS, z + sin * FLOOR_RADIUS) - floor) <= FLOOR_RELIEF;
			if (floor < MIN_HEIGHT || !flat || open > MAX_OPEN_DIRECTIONS) {
				return null;
			}
			center[0] += 2.0 / DIRECTIONS * cos * Math.min(wall, CENTERING_REACH);
			center[1] += 2.0 / DIRECTIONS * sin * Math.min(wall, CENTERING_REACH);
		}
		return center;
	}

	private static double[] reach(double x, double z, DoubleBinaryOperator height, Random random) {
		double floor = height.applyAsDouble(x, z);
		double[] reach = new double[DIRECTIONS];
		for (int i = 0; i < DIRECTIONS; i++) {
			double limit = MAX_RADIUS * (1.0 - IRREGULARITY * random.nextDouble());
			reach[i] = FLOOR_RADIUS;
			while (reach[i] < limit && Math.abs(height.applyAsDouble(x + Math.cos(angle(i)) * reach[i], z + Math.sin(angle(i)) * reach[i]) - floor)
					< WALL_HEIGHT) {
				reach[i]++;
			}
		}
		return reach;
	}

	private static double angle(int direction) {
		return 2.0 * Math.PI * direction / DIRECTIONS;
	}

	boolean contains(double px, double pz) {
		double distance = Math.hypot(px - x, pz - z);
		if (distance > MAX_RADIUS + 1.0) {
			return false;
		}
		double direction = DIRECTIONS * (1.0 + Math.atan2(pz - z, px - x) / (2.0 * Math.PI));
		int before = (int) direction;
		return distance <= Interpolation.lerp(direction - before, reach[before % DIRECTIONS], reach[(before + 1) % DIRECTIONS]);
	}
}

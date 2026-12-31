package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Mushroom islands in the ocean margin, each a dome along vanilla's step onto its mushroom islands. Details: docs/agents/island-
 * shape.md.
 *
 * @param islets the islets that found room
 * @param radius mean radius, varied by {@link #IRREGULARITY}
 */
record MushroomIslets(List<Islet> islets, double radius) {
	static final MushroomIslets NONE = new MushroomIslets(List.of(), 0.0);
	/** Vanilla's offset spline climbs from the deep sea floor at {@code FOOT} to the island top at {@code TOP}, with zero slopes at both. */
	private static final double FOOT_CONTINENTALNESS = -1.02;
	private static final double TOP_CONTINENTALNESS = -1.1;
	/** Share of the way to the center over which the height rises; further in the top stays flat. */
	private static final double DOME_SHARE = 0.6;
	/** Share over which an islet blends from the surrounding sea floor into its dome. */
	private static final double BLEND_SHARE = 0.1;
	/** The radius varies by up to this share, so that no islet is round. */
	private static final double IRREGULARITY = 0.2;
	private static final double MAX_RADIUS = 60.0;
	private static final double MIN_RADIUS = 36.0;
	/** Off the undeformed outline, where the sea floor has fallen to vanilla's deep ocean (-0.51), so islets rise from flat ground. */
	private static final double START_BLOCKS = 64.0;
	/** Keeps the ocean uniform at the wrap seam. */
	private static final double SEAM_CLEARANCE_BLOCKS = 16.0;
	/** Share of their even spacing around the island. */
	private static final double ANGLE_JITTER = 0.3;

	record Islet(double x, double z, Lobes outline) {
		double radiusScale(double dx, double dz) {
			return 1.0 + IRREGULARITY * (1.0 - 2.0 * outline.depth(Math.atan2(dz, dx)));
		}
	}

	MushroomIslets {
		islets = List.copyOf(islets);
	}

	/** Narrow margins get smaller islets or none. */
	static MushroomIslets place(IslandGeometry geometry, int count, Random random) {
		int margin = geometry.marginBlocks();
		double radius = Math.min(MAX_RADIUS, (margin - START_BLOCKS - SEAM_CLEARANCE_BLOCKS) / 2.0 / (1.0 + IRREGULARITY));
		if (count <= 0 || radius < MIN_RADIUS) {
			return NONE;
		}
		double extent = radius * (1.0 + IRREGULARITY);
		double nearest = START_BLOCKS + extent;
		double farthest = Math.max(nearest, margin - SEAM_CLEARANCE_BLOCKS - extent);
		double spacing = 2.0 * Math.PI / count;
		double startAngle = random.nextDouble() * 2.0 * Math.PI;
		double halfSize = geometry.halfSize();
		List<Islet> islets = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			double angle = startAngle + spacing * (i + ANGLE_JITTER * (2.0 * random.nextDouble() - 1.0));
			double intoMargin = Interpolation.lerp(random.nextDouble(), nearest, farthest);
			double dirX = Math.cos(angle);
			double dirZ = Math.sin(angle);
			// The superellipse radius grows linearly along a ray, and it bounds the distance to the seam on both axes.
			double distance = (halfSize - margin + intoMargin) / (halfSize * geometry.regularRadius(dirX, dirZ));
			islets.add(new Islet(dirX * distance, dirZ * distance, Lobes.islet(random.nextLong())));
		}
		return new MushroomIslets(islets, radius);
	}

	/** 0 outside, 1 at the center of the closest islet. */
	double depth(double x, double z) {
		double deepest = 0.0;
		double extent = radius * (1.0 + IRREGULARITY);
		for (Islet islet : islets) {
			double dx = x - islet.x();
			double dz = z - islet.z();
			double distance = Math.hypot(dx, dz);
			if (distance < extent) {
				deepest = Math.max(deepest, 1.0 - distance / (radius * islet.radiusScale(dx, dz)));
			}
		}
		return deepest;
	}

	static float continentalness(float continentalness, double depth) {
		if (depth <= 0.0) {
			return continentalness;
		}
		double height = Math.sin(0.5 * Math.PI * Math.min(1.0, depth / DOME_SHARE));
		double dome = Interpolation.lerp(stepShare(height), FOOT_CONTINENTALNESS, TOP_CONTINENTALNESS);
		double blended = Interpolation.lerp(Math.min(1.0, depth / BLEND_SHARE), continentalness, dome);
		return (float) Math.min(continentalness, blended);
	}

	/** The inverse of the smoothstep that vanilla's spline climbs with. */
	private static double stepShare(double height) {
		return 0.5 - Math.sin(Math.asin(1.0 - 2.0 * height) / 3.0);
	}
}

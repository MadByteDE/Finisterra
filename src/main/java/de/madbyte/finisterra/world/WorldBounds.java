package de.madbyte.finisterra.world;

import java.util.ArrayList;
import java.util.List;

/** Square world of {@code sizeBlocks} centered on the origin, covering [-size/2, size/2) on both axes. */
public record WorldBounds(int sizeBlocks) {
	public record Position(double x, double z) {
	}

	public WorldBounds {
		if (sizeBlocks <= 0 || sizeBlocks % 2 != 0) {
			throw new IllegalArgumentException("World size must be positive and even, got " + sizeBlocks);
		}
	}

	public int halfSize() {
		return sizeBlocks / 2;
	}

	public boolean contains(double x, double z) {
		return containsCoordinate(x) && containsCoordinate(z);
	}

	/** Distance to the nearest world edge; negative outside the world. */
	public double distanceToEdge(double x, double z) {
		return Math.min(halfSize() - Math.abs(x), halfSize() - Math.abs(z));
	}

	/** Maps a coordinate onto the opposite side of the world when it lies outside, keeping its offset to the edge. */
	public double wrap(double coordinate) {
		return coordinate - sizeBlocks * Math.floor((coordinate + halfSize()) / sizeBlocks);
	}

	/** Keeps a coordinate inside the world, at least {@code margin} away from the edges. */
	public double clampInside(double coordinate, double margin) {
		return Math.clamp(coordinate, -halfSize() + margin, halfSize() - margin);
	}

	/**
	 * Positions on the opposite side(s) of the world that correspond to the given one, for every edge closer than
	 * {@code distance}. Near a corner this includes the diagonally opposite position.
	 */
	public List<Position> oppositePositionsNear(double x, double z, double distance) {
		List<Position> positions = new ArrayList<>();
		for (double offsetX : offsetsTowardsOppositeSide(x, distance)) {
			for (double offsetZ : offsetsTowardsOppositeSide(z, distance)) {
				if (offsetX != 0.0 || offsetZ != 0.0) {
					positions.add(new Position(x + offsetX, z + offsetZ));
				}
			}
		}
		return positions;
	}

	private double[] offsetsTowardsOppositeSide(double coordinate, double distance) {
		if (halfSize() - coordinate < distance) {
			return new double[] {0.0, -sizeBlocks};
		}
		if (coordinate + halfSize() < distance) {
			return new double[] {0.0, sizeBlocks};
		}
		return new double[] {0.0};
	}

	private boolean containsCoordinate(double coordinate) {
		return coordinate >= -halfSize() && coordinate < halfSize();
	}
}

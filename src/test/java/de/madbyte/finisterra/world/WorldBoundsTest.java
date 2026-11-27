package de.madbyte.finisterra.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WorldBoundsTest {
	private static final WorldBounds BOUNDS = new WorldBounds(1000);

	@Test
	void positionsOutsideWrapToTheOppositeSideKeepingTheirOffset() {
		assertEquals(-494.0, BOUNDS.wrap(506.0));
		assertEquals(499.0, BOUNDS.wrap(-501.0));
		assertEquals(10.0, BOUNDS.wrap(10.0));
	}

	/** Near a corner the opposite sides are those across both edges and the diagonal. */
	@Test
	void nearACornerThreeOppositePositionsArePreloaded() {
		assertEquals(3, BOUNDS.oppositePositionsNear(490.0, -490.0, 64.0).size());
		assertEquals(1, BOUNDS.oppositePositionsNear(490.0, 0.0, 64.0).size());
		assertEquals(0, BOUNDS.oppositePositionsNear(0.0, 0.0, 64.0).size());
	}
}

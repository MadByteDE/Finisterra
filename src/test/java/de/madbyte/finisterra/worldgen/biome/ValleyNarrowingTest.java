package de.madbyte.finisterra.worldgen.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ValleyNarrowingTest {
	/** Valleys shrink, the slices keep their order and sign, and the border to the mid slice stays where it is. */
	@Test
	void narrowingKeepsTheSlices() {
		float stretch = 3.0F;
		float previous = 0.0F;
		for (float weirdness = 0.0F; weirdness <= 1.0F; weirdness += 0.01F) {
			float narrowed = ValleyNarrowing.narrow(weirdness, stretch);
			assertTrue(narrowed >= previous, "not monotonic at " + weirdness);
			assertEquals(-narrowed, ValleyNarrowing.narrow(-weirdness, stretch), 1.0E-6F);
			previous = narrowed;
		}
		assertEquals(ValleyNarrowing.VALLEY, ValleyNarrowing.narrow(ValleyNarrowing.VALLEY / stretch, stretch), 1.0E-6F);
		assertEquals(ValleyNarrowing.LOW_LIMIT, ValleyNarrowing.narrow(ValleyNarrowing.LOW_LIMIT, stretch), 1.0E-6F);
	}
}

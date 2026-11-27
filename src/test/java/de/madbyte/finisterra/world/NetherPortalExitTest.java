package de.madbyte.finisterra.world;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import org.junit.jupiter.api.Test;

class NetherPortalExitTest {
	/** Exits far out in the nether lead onto land the coast leaves alone, with and without wrapping. */
	@Test
	void exitsLeadOntoTheIsland() {
		IslandShape shape = IslandGeometry.of(FiniteWorldSettings.DEFAULT).withCoastSeed(1);
		for (double angle = 0.0; angle < 2.0 * Math.PI; angle += Math.PI / 8.0) {
			for (boolean wrapping : new boolean[] {false, true}) {
				WorldBounds.Position exit = NetherPortalExit.inOverworld(shape, wrapping, 5000.0 * Math.cos(angle), 5000.0 * Math.sin(angle));
				assertTrue(shape.isClearOfCoast(exit.x(), exit.z()), "angle " + angle + ", wrapping " + wrapping + ": " + exit);
			}
		}
	}
}

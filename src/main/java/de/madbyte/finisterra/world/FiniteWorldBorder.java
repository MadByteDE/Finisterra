package de.madbyte.finisterra.world;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.border.WorldBorder;

/**
 * Manages the vanilla world border of a finite world: with wrapping far outside the world, only against runaway chunk
 * generation; without wrapping the vanilla default, with endless deep ocean beyond the edge. A border set by an operator
 * is left alone.
 */
public final class FiniteWorldBorder {
	/** Larger than the maximum render distance (32 chunks), so the border wall never becomes visible. */
	private static final int MIN_PADDING_BLOCKS = 64 * 16;

	private FiniteWorldBorder() {
	}

	public static void apply(ServerLevel level, FiniteWorldSettings settings, boolean wrapping) {
		WorldBorder border = level.getWorldBorder();
		if (!isManaged(border.getSize(), border.getCenterX(), border.getCenterZ(), settings)) {
			Finisterra.LOGGER.info("Keeping the world border of {} blocks set by an operator", border.getSize());
			return;
		}
		double size = sizeFor(settings, wrapping);
		if (border.getSize() != size) {
			border.setCenter(0.0, 0.0);
			border.setSize(size);
			Finisterra.LOGGER.info("Set the world border to {} blocks", size);
		}
	}

	private static double sizeFor(FiniteWorldSettings settings, boolean wrapping) {
		// Before 26.1 the overworld border applies to every dimension and would shrink the Nether, so there is none.
		//? if >=26.1 {
		int size = settings.worldBlocks();
		return wrapping ? size + 2.0 * Math.max(size, MIN_PADDING_BLOCKS) : WorldBorder.MAX_SIZE;
		//?} else {
		/*return WorldBorder.MAX_SIZE;
		*///?}
	}

	/** The vanilla default or one of the borders this class sets. */
	private static boolean isManaged(double size, double centerX, double centerZ, FiniteWorldSettings settings) {
		return size >= WorldBorder.MAX_SIZE || size == sizeFor(settings, true) && centerX == 0.0 && centerZ == 0.0;
	}
}

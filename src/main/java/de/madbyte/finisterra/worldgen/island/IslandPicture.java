package de.madbyte.finisterra.worldgen.island;

/** The island's outline as a picture for the settings screen: the whole world from seam to seam, north at the top. */
public final class IslandPicture {
	private static final int LAND = 0xFF5D9447;
	private static final int SHALLOWS = 0xFF4A8CC4;
	private static final int SEA_FLOOR = 0xFF2F5F96;
	private static final int OPEN_OCEAN = 0xFF1D3A63;
	private static final int ISLET = 0xFF9A72AE;

	private IslandPicture() {
	}

	/** One colour (ARGB) per pixel, row by row, {@code pixels} a side. */
	public static int[] colors(IslandShape shape, int pixels) {
		double size = 2.0 * shape.geometry().halfSize();
		int[] colors = new int[pixels * pixels];
		for (int row = 0; row < pixels; row++) {
			for (int column = 0; column < pixels; column++) {
				double x = (column + 0.5) * size / pixels - size / 2.0;
				double z = (row + 0.5) * size / pixels - size / 2.0;
				colors[row * pixels + column] = color(shape, x, z);
			}
		}
		return colors;
	}

	private static int color(IslandShape shape, double x, double z) {
		double coast = shape.coastPosition(x, z);
		if (shape.blocksBehindShore(coast) >= 0.0) {
			return LAND;
		}
		if (shape.isletDepth((int) Math.floor(x), (int) Math.floor(z)) > 0.0) {
			return ISLET;
		}
		if (coast == Double.NEGATIVE_INFINITY) {
			return OPEN_OCEAN;
		}
		return coast < 0.0 ? SEA_FLOOR : SHALLOWS;
	}
}

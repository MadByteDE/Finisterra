package de.madbyte.finisterra.client.screen;

import java.util.Optional;
import java.util.function.IntPredicate;

/**
 * The pane YACL clips a description's image and text to; it scrolls both when they are taller. Unscrolled, the image
 * starts at the pane's top.
 */
record DescriptionPane(int top, int bottom) {
	/** YACL's space between the image and the text below it. */
	static final int TEXT_GAP = 5;
	private static final int TEXT_LINES = 9;
	private static final int MIN_IMAGE = 64;
	private static final int SCAN_LIMIT = 4096;
	private static final int SCAN_STEP = 8;

	/**
	 * @param inPane whether a row of the screen lies inside the clipping, at the image's left edge
	 * @param y      the image's top as drawn; above the pane by as much as YACL has scrolled
	 */
	static Optional<DescriptionPane> of(IntPredicate inPane, int y) {
		// Even steps, as a long text may scroll the image further above the pane than the pane is tall.
		int inside = y;
		while (!inPane.test(inside) && inside - y < SCAN_LIMIT) {
			inside += SCAN_STEP;
		}
		if (!inPane.test(inside)) {
			return Optional.empty();
		}
		return Optional.of(new DescriptionPane(edge(inPane, inside, -1), edge(inPane, inside, 1) + 1));
	}

	/** The last row inside the pane from {@code inside} on in {@code direction}. */
	private static int edge(IntPredicate inPane, int inside, int direction) {
		int step = 1;
		while (inPane.test(inside + step * direction) && step < SCAN_LIMIT) {
			inside += step * direction;
			step *= 2;
		}
		int outside = inside + step * direction;
		while (Math.abs(outside - inside) > 1) {
			int middle = (inside + outside) >> 1;
			if (inPane.test(middle)) {
				inside = middle;
			} else {
				outside = middle;
			}
		}
		return inside;
	}

	/**
	 * The side of a square image, the same for every description, as the text scrolls below it: what leaves room for
	 * {@value #TEXT_LINES} lines of text, but between half and two thirds of the pane.
	 */
	int imageSize(int width, int lineHeight) {
		int height = bottom - top;
		int room = Math.clamp(height - TEXT_GAP - TEXT_LINES * lineHeight, height / 2, height * 2 / 3);
		return Math.clamp(room, minimum(width), width);
	}

	static int minimum(int width) {
		return Math.min(MIN_IMAGE, width);
	}
}

package de.madbyte.finisterra.client.screen;

import java.util.Optional;
import java.util.function.IntPredicate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * The pane YACL clips a description's image and text to; it scrolls both when they are taller. Unscrolled, the image
 * starts at the pane's top.
 */
record DescriptionPane(int top, int bottom) {
	/** YACL's space between the image and the text below it. */
	private static final int TEXT_GAP = 5;
	private static final int MIN_IMAGE = 64;
	private static final int SCAN_LIMIT = 4096;

	/**
	 * @param inPane whether a row of the screen lies inside the clipping, at the image's left edge
	 * @param y      the image's top as drawn; outside the pane only while YACL scrolls, as the text alone is too tall
	 */
	static Optional<DescriptionPane> of(IntPredicate inPane, int y) {
		if (!inPane.test(y)) {
			return Optional.empty();
		}
		int inside = y;
		int step = 1;
		while (inPane.test(inside + step) && step < SCAN_LIMIT) {
			inside += step;
			step *= 2;
		}
		int outside = inside + step;
		while (outside - inside > 1) {
			int middle = (inside + outside) >>> 1;
			if (inPane.test(middle)) {
				inside = middle;
			} else {
				outside = middle;
			}
		}
		return Optional.of(new DescriptionPane(y, outside));
	}

	/** The side of a square image that leaves room for the text below it, at most the pane's width. */
	int imageSize(Component text, int width) {
		Font font = Minecraft.getInstance().font;
		int textHeight = font.split(text, width).size() * font.lineHeight;
		return Math.clamp(bottom - top - TEXT_GAP - textHeight, minimum(width), width);
	}

	static int minimum(int width) {
		return Math.min(MIN_IMAGE, width);
	}
}

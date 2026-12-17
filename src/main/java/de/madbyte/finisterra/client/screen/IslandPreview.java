package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.density.ClimateFunction;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandPicture;

import dev.isxander.yacl3.gui.image.ImageRenderer;

import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.util.Util;
import net.minecraft.world.level.levelgen.WorldOptions;

import org.jspecify.annotations.Nullable;

/**
 * The island's outline above the descriptions of the options that shape it. It is drawn anew only once the values have
 * rested for a moment, so dragging a slider computes it once; the old picture stays until the new one is ready.
 */
public final class IslandPreview implements ImageRenderer {
	private static final long QUIET_MILLIS = 250;
	private static final int PIXELS = 128;

	private final Supplier<FiniteWorldSettings> pending;
	private final Seed seed;
	private long changedAt;
	private boolean changed = true;
	private @Nullable Request requested;
	private volatile @Nullable Request latest;
	private volatile int @Nullable [] colors;

	/** What a picture shows: it is computed again only if this differs. */
	private record Request(IslandGeometry geometry, long coastSeed) {
	}

	/**
	 * The seed of the world being created, which the preview needs fixed: an empty field gets a random one, as the world
	 * would anyway.
	 */
	public record Seed(Supplier<String> text, Consumer<String> set) {
		long value() {
			OptionalLong parsed = WorldOptions.parseSeed(text.get());
			if (parsed.isPresent()) {
				return parsed.getAsLong();
			}
			long random = WorldOptions.randomSeed();
			set.accept(Long.toString(random));
			return random;
		}

		void reroll() {
			set.accept(Long.toString(WorldOptions.randomSeed()));
		}
	}

	/** @param pending the settings as set so far */
	IslandPreview(Supplier<FiniteWorldSettings> pending, Seed seed) {
		this.pending = pending;
		this.seed = seed;
		// The first picture at once.
		this.changedAt = Util.getMillis() - QUIET_MILLIS;
	}

	void changed() {
		changed = true;
		changedAt = Util.getMillis();
	}

	void reroll() {
		seed.reroll();
		changed();
	}

	@Override
	//? if >=26.1 {
	public int render(GuiGraphicsExtractor graphics, int x, int y, int renderWidth, float tickDelta) {
	//?} else {
	/*public int render(GuiGraphics graphics, int x, int y, int renderWidth, float tickDelta) {
	*///?}
		requestIfQuiet();
		int[] picture = colors;
		if (picture != null) {
			// Pixels of one colour next to each other in a row are drawn as one rectangle.
			for (int row = 0; row < PIXELS; row++) {
				int top = y + row * renderWidth / PIXELS;
				int bottom = y + (row + 1) * renderWidth / PIXELS;
				int start = 0;
				for (int column = 1; column <= PIXELS; column++) {
					if (column == PIXELS || picture[row * PIXELS + column] != picture[row * PIXELS + start]) {
						graphics.fill(x + start * renderWidth / PIXELS, top, x + column * renderWidth / PIXELS, bottom, picture[row * PIXELS + start]);
						start = column;
					}
				}
			}
		}
		return renderWidth;
	}

	private void requestIfQuiet() {
		if (!changed || Util.getMillis() - changedAt < QUIET_MILLIS) {
			return;
		}
		changed = false;
		Request request = new Request(IslandGeometry.of(pending.get()), ClimateFunction.coastSeed(seed.value()));
		if (request.equals(requested)) {
			return;
		}
		requested = request;
		latest = request;
		CompletableFuture.supplyAsync(() -> IslandPicture.colors(request.geometry().withCoastSeed(request.coastSeed()), PIXELS), Util.backgroundExecutor())
				.thenAccept(picture -> {
					if (request == latest) {
						colors = picture;
					}
				});
	}

	@Override
	public void close() {
		// Drawn with plain rectangles, so nothing to free; the same preview serves several descriptions.
	}
}

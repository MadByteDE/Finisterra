package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.PreviewWorld;
import de.madbyte.finisterra.worldgen.density.ClimateFunction;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandPicture;

import dev.isxander.yacl3.gui.image.ImageRenderer;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Holder;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldOptions;

import org.jspecify.annotations.Nullable;

/**
 * The island above the descriptions of the options that shape it: first its outline, then its biomes and relief. Each is
 * computed anew only once the values have rested for a moment, so dragging a slider computes them once; the old picture
 * stays until a new one is ready.
 */
public final class IslandPreview {
	private static final long OUTLINE_QUIET_MILLIS = 250;
	private static final long SURFACE_QUIET_MILLIS = 750;
	private static final int PIXELS = 128;
	/** Faint white, so that land under the seed (a mushroom islet) still shows. */
	private static final int SEED_COLOR = 0x60FFFFFF;
	private static final long HOVER_DELAY_MILLIS = 500;

	private final Supplier<FiniteWorldSettings> pending;
	private final Seed seed;
	private final PreviewWorld world;
	private final Function<Holder<Biome>, List<Component>> biomeInfo;
	/** The picture pixel under the mouse, or -1, and since when the mouse is on it. */
	private int hoverPixel = -1;
	private long hoverSince;
	private long changedAt;
	private boolean outlineDue = true;
	private boolean surfaceDue = true;
	private volatile @Nullable Outline outline;
	private volatile @Nullable Surface surface;
	private volatile @Nullable Picture shown;

	/** What an outline shows: it is computed again only if this differs. */
	private record Outline(IslandGeometry geometry, long coastSeed) {
		static Outline of(FiniteWorldSettings settings, long seed) {
			return new Outline(IslandGeometry.of(settings), ClimateFunction.coastSeed(seed));
		}

		int[] colors() {
			return IslandPicture.colors(geometry.withCoastSeed(coastSeed), PIXELS);
		}
	}

	/** What a picture of the biomes shows. */
	private record Surface(FiniteWorldSettings settings, long seed) {
	}

	/** @param surface null while only the outline is shown, as {@code biomes} */
	private record Picture(Outline outline, @Nullable Surface surface, int[] colors, @Nullable List<Holder<Biome>> biomes) {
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

	/**
	 * @param pending   the settings as set so far
	 * @param biomeInfo the lines shown for the biome under the mouse
	 */
	IslandPreview(Supplier<FiniteWorldSettings> pending, Seed seed, PreviewWorld world, Function<Holder<Biome>, List<Component>> biomeInfo) {
		this.pending = pending;
		this.seed = seed;
		this.world = world;
		this.biomeInfo = biomeInfo;
		// The first outline at once.
		this.changedAt = Util.getMillis() - OUTLINE_QUIET_MILLIS;
	}

	void changed() {
		outlineDue = true;
		surfaceDue = true;
		changedAt = Util.getMillis();
	}

	void reroll() {
		seed.reroll();
		changed();
	}

	/**
	 * The preview with one description's text below it, drawn here and not by YACL, so that scrolling a long text leaves
	 * the picture in place.
	 *
	 * @param text the description, the same component even when its lines change
	 */
	ImageRenderer fitting(Component text) {
		return new Fitted(text);
	}

	/** Draws the picture as a square of {@code size}; pixels of one colour next to each other in a row become one rectangle. */
	private void draw(Painter painter, int x, int y, int size) {
		requestIfQuiet();
		Picture current = shown;
		if (current == null) {
			return;
		}
		int[] picture = current.colors();
		for (int row = 0; row < PIXELS; row++) {
			int top = y + row * size / PIXELS;
			int bottom = y + (row + 1) * size / PIXELS;
			int start = 0;
			for (int column = 1; column <= PIXELS; column++) {
				if (column == PIXELS || picture[row * PIXELS + column] != picture[row * PIXELS + start]) {
					painter.fill(x + start * size / PIXELS, top, x + column * size / PIXELS, bottom, picture[row * PIXELS + start]);
					start = column;
				}
			}
		}
		if (Snowfall.inSeason()) {
			Snowfall.draw(painter, x, y, size);
		}
	}

	/** The graphics' fill, whose type differs between versions. */
	interface Painter {
		void fill(int x0, int y0, int x1, int y1, int color);
	}

	/** The graphics' text with shadow, whose type differs between versions. */
	private interface Writer {
		void text(FormattedCharSequence text, int x, int y, int color);
	}

	/** The biome under the mouse on the picture as last drawn. */
	Optional<Holder<Biome>> hoveredBiome() {
		Picture current = shown;
		return hoverPixel >= 0 && current != null && current.biomes() != null ? Optional.of(current.biomes().get(hoverPixel)) : Optional.empty();
	}

	private final class Fitted implements ImageRenderer {
		private final Component text;

		Fitted(Component text) {
			this.text = text;
		}

		@Override
		//? if >=26.1 {
		public int render(GuiGraphicsExtractor graphics, int x, int y, int renderWidth, float tickDelta) {
		//?} else {
		/*public int render(GuiGraphics graphics, int x, int y, int renderWidth, float tickDelta) {
		*///?}
			Font font = Minecraft.getInstance().font;
			List<FormattedCharSequence> lines = font.split(text, renderWidth);
			int textHeight = lines.size() * font.lineHeight;
			DescriptionPane pane = DescriptionPane.of(row -> graphics.containsPointInScissor(x, row), y).orElse(new DescriptionPane(y, y));
			int room = pane.imageSize(renderWidth, font.lineHeight);
			// The picture stays at the pane's top while YACL scrolls; only the text below it moves.
			int top = Math.max(pane.top(), y);
			int scrolled = top - y;
			// Drawn in screen pixels, so that every pixel of the picture covers as many of them as the others.
			int scale = (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale());
			int size = sharpSize(room * scale);
			int left = x * scale + (renderWidth * scale - size) / 2;
			int shown = Math.ceilDiv(size, scale);
			//? if >=26.1 {
			Writer writer = (text, textX, textY, color) -> graphics.text(font, text, textX, textY, color, true);
			//?} else {
			/*Writer writer = (text, textX, textY, color) -> graphics.drawString(font, text, textX, textY, color, true);
			*///?}
			//? if >=26.1 {
			graphics.pose().pushMatrix();
			graphics.pose().scale(1.0F / scale, 1.0F / scale);
			draw(graphics::fill, left, top * scale, size);
			graphics.pose().popMatrix();
			//?} else {
			/*graphics.pose().pushPose();
			graphics.pose().scale(1.0F / scale, 1.0F / scale, 1.0F);
			draw(graphics::fill, left, top * scale, size);
			graphics.pose().popPose();
			*///?}
			// The seed on the sea at the bottom edge, so that a screenshot of the picture tells it.
			Component seedText = Component.literal(seed.text().get());
			int textWidth = font.width(seedText);
			if (textWidth <= shown - 4) {
				writer.text(seedText.getVisualOrderText(), x + (renderWidth - textWidth) / 2, top + shown - font.lineHeight - 1, SEED_COLOR);
			}
			int textTop = top + shown + DescriptionPane.TEXT_GAP;
			graphics.enableScissor(x, textTop, x + renderWidth, pane.bottom());
			for (int line = 0; line < lines.size(); line++) {
				writer.text(lines.get(line), x, textTop - scrolled + line * font.lineHeight, 0xFFFFFFFF);
			}
			graphics.disableScissor();
			// Mouse in GUI units, as the tooltip takes it.
			var window = Minecraft.getInstance().getWindow();
			//? if >=26.1 {
			double mouseX = Minecraft.getInstance().mouseHandler.getScaledXPos(window);
			double mouseY = Minecraft.getInstance().mouseHandler.getScaledYPos(window);
			//?} else {
			/*double mouseX = Minecraft.getInstance().mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
			double mouseY = Minecraft.getInstance().mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
			*///?}
			int column = (int) Math.floor((mouseX * scale - left) * PIXELS / size);
			int row = (int) Math.floor((mouseY * scale - top * scale) * PIXELS / size);
			List<FormattedCharSequence> hovered = hoveredLines(font, column, row, renderWidth);
			if (!hovered.isEmpty()) {
				//? if >=26.1 {
				graphics.setTooltipForNextFrame(font, hovered, (int) mouseX, (int) mouseY);
				//?} else {
				/*Minecraft.getInstance().screen.setTooltipForNextRenderPass(hovered);
				*///?}
			}
			// YACL's own text is empty and follows this height after its gap, so it scrolls exactly as far as this text needs.
			return shown + textHeight;
		}

		/** The lines of the biome at a picture pixel, once the mouse has rested on that pixel for a moment; else none. */
		private List<FormattedCharSequence> hoveredLines(Font font, int column, int row, int width) {
			Picture current = shown;
			if (current == null || current.biomes() == null || column < 0 || row < 0 || column >= PIXELS || row >= PIXELS) {
				hoverPixel = -1;
				return List.of();
			}
			int pixel = row * PIXELS + column;
			if (pixel != hoverPixel) {
				hoverPixel = pixel;
				hoverSince = Util.getMillis();
			}
			if (Util.getMillis() - hoverSince < HOVER_DELAY_MILLIS) {
				return List.of();
			}
			return biomeInfo.apply(current.biomes().get(pixel)).stream()
					.flatMap(line -> font.split(line, width).stream())
					.toList();
		}

		/** The largest whole multiple of the picture that fits, unless that loses more than an eighth: then all the room. */
		private static int sharpSize(int room) {
			int sharp = room / PIXELS * PIXELS;
			return sharp >= room - room / 8 ? sharp : room;
		}

		@Override
		public void close() {
			// Drawn with plain rectangles, so nothing to free.
		}
	}

	private void requestIfQuiet() {
		long quiet = Util.getMillis() - changedAt;
		if (outlineDue && quiet >= OUTLINE_QUIET_MILLIS) {
			outlineDue = false;
			requestOutline();
		}
		if (surfaceDue && quiet >= SURFACE_QUIET_MILLIS) {
			surfaceDue = false;
			requestSurface();
		}
	}

	private void requestOutline() {
		Outline request = Outline.of(pending.get(), seed.value());
		if (!request.equals(outline)) {
			outline = request;
			compute(() -> new Picture(request, null, request.colors(), null));
		}
	}

	private void requestSurface() {
		Surface request = new Surface(pending.get(), seed.value());
		if (request.equals(surface)) {
			return;
		}
		surface = request;
		compute(() -> {
			// Skipped if a newer request came while this one waited for a thread.
			if (request != surface) {
				return null;
			}
			Outline shape = Outline.of(request.settings(), request.seed());
			PreviewWorld.Picture picture = world.picture(request.settings(), request.seed(), PIXELS);
			return new Picture(shape, request, picture.colors(), picture.surface().biomes());
		});
	}

	/** Computes a picture in the background and shows it, if it is still wanted. */
	private void compute(Supplier<@Nullable Picture> picture) {
		CompletableFuture.supplyAsync(picture, Util.backgroundExecutor()).whenComplete((result, error) -> {
			if (error != null) {
				Finisterra.LOGGER.warn("The island preview could not be computed", error);
			} else if (result != null) {
				show(result);
			}
		});
	}

	/** Shows a picture of the latest outline, unless the biomes of the same outline are shown or a newer picture is due. */
	private synchronized void show(Picture picture) {
		Picture current = shown;
		boolean newerOutlineDue = !picture.outline().equals(outline);
		boolean newerBiomesDue = picture.surface() != null && picture.surface() != surface;
		boolean wouldHideBiomes = picture.surface() == null && current != null && current.surface() != null
				&& current.outline().equals(picture.outline());
		if (!newerOutlineDue && !newerBiomesDue && !wouldHideBiomes) {
			shown = picture;
		}
	}
}

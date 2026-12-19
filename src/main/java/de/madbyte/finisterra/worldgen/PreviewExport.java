package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/**
 * Development aid for measurements: in dev runs only (the run configurations set {@code finisterra.devTools}), the server
 * renders the island previews listed in {@code finisterra-preview-jobs.json} in its folder when it starts, as PNG and raw data.
 * Jobs: {@code {"out": dir, "jobs": [{"name", "seed", "pixels", "scale", "settings": {fields of settings.json}}]}}.
 */
public final class PreviewExport {
	private static final String ENABLED = "finisterra.devTools";
	private static final Path JOBS = Path.of("finisterra-preview-jobs.json");

	private PreviewExport() {
	}

	public static void runIfRequested(MinecraftServer server, FiniteBiomeSource source) {
		if (Boolean.getBoolean(ENABLED) && Files.isRegularFile(JOBS)) {
			Jobs.run(server, source);
		}
	}

	/** Loaded only when asked for: servers on a Java runtime without the desktop module (images) never touch it. */
	private static final class Jobs {
		private static final int RAW_FORMAT = 1;

		private Jobs() {
		}

		static void run(MinecraftServer server, FiniteBiomeSource source) {
			try {
				JsonObject request = JsonParser.parseString(Files.readString(JOBS)).getAsJsonObject();
				Path out = Path.of(request.get("out").getAsString());
				Files.createDirectories(out);
				PreviewWorld world = new PreviewWorld(source, ((NoiseBasedChunkGenerator) server.overworld().getChunkSource().getGenerator())
						.generatorSettings().value(), server.registryAccess());
				JsonArray jobs = request.getAsJsonArray("jobs");
				JsonObject done = new JsonObject();
				for (JsonElement element : jobs) {
					JsonObject job = element.getAsJsonObject();
					long start = System.nanoTime();
					String name = job.get("name").getAsString();
					FiniteWorldSettings settings = withOverrides(source.settings(), job.getAsJsonObject("settings"));
					int pixels = job.get("pixels").getAsInt();
					int scale = job.has("scale") ? job.get("scale").getAsInt() : 1;
					PreviewWorld.Picture picture = world.picture(settings, job.get("seed").getAsLong(), pixels);
					writePng(out.resolve(name + ".png"), picture.colors(), pixels, scale);
					writeRaw(out.resolve(name + ".bin"), picture, pixels, (int) Math.round(2.0 * IslandGeometry.of(settings).halfSize()));
					done.addProperty(name, (System.nanoTime() - start) / 1_000_000);
				}
				Files.writeString(out.resolve("done.json"), done.toString());
				Finisterra.LOGGER.info("Preview export: {} islands written to {}", jobs.size(), out);
			} catch (IOException | RuntimeException e) {
				Finisterra.LOGGER.error("Preview export failed", e);
			}
		}

		/** The world's settings with the job's fields replaced, as a config file would replace them. */
		private static FiniteWorldSettings withOverrides(FiniteWorldSettings base, JsonObject overrides) {
			JsonObject json = FiniteWorldSettings.CODEC.encodeStart(JsonOps.INSTANCE, base).getOrThrow().getAsJsonObject().deepCopy();
			if (overrides != null) {
				overrides.entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue()));
			}
			return FiniteWorldSettings.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		}

		private static void writePng(Path file, int[] colors, int pixels, int scale) throws IOException {
			BufferedImage image = new BufferedImage(pixels * scale, pixels * scale, BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < pixels * scale; y++) {
				for (int x = 0; x < pixels * scale; x++) {
					image.setRGB(x, y, colors[(y / scale) * pixels + x / scale]);
				}
			}
			ImageIO.write(image, "png", file.toFile());
		}

		/**
		 * Big-endian: format, pixels, world size in blocks, the biome palette (count, then ids), then per pixel row by row the
		 * outline's colour (int), the estimated ground height above the sea (float) and the biome's palette index (short).
		 */
		private static void writeRaw(Path file, PreviewWorld.Picture picture, int pixels, int worldBlocks) throws IOException {
			List<String> palette = new ArrayList<>();
			Map<Holder<Biome>, Integer> indices = new HashMap<>();
			short[] biomes = new short[pixels * pixels];
			for (int pixel = 0; pixel < biomes.length; pixel++) {
				biomes[pixel] = indices.computeIfAbsent(picture.surface().biomes().get(pixel), biome -> {
					palette.add(biome.unwrapKey().orElseThrow().identifier().toString());
					return palette.size() - 1;
				}).shortValue();
			}
			try (DataOutputStream data = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
				data.writeInt(RAW_FORMAT);
				data.writeInt(pixels);
				data.writeInt(worldBlocks);
				data.writeInt(palette.size());
				for (String id : palette) {
					data.writeUTF(id);
				}
				for (int color : picture.outline()) {
					data.writeInt(color);
				}
				for (float height : picture.surface().heights()) {
					data.writeFloat(height);
				}
				for (short biome : biomes) {
					data.writeShort(biome);
				}
			}
		}
	}
}

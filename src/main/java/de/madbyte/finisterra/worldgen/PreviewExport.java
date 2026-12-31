package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;
import de.madbyte.finisterra.config.ServerConfig;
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
import java.util.Optional;
import java.util.function.Function;

import javax.imageio.ImageIO;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/**
 * Development aid for measurements, only with {@code finisterra.devTools} (set by the run configurations): on start, the server
 * renders the previews listed in {@code finisterra-preview-jobs.json} in its folder as PNG and raw data, and writes the
 * preview's colour of every biome. The world's own settings play no part. Jobs:
 * {@code {"out": dir, "jobs": [{"name", "seed", "pixels", "scale", "settings": {fields of settings.json}}]}}.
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
				Function<String, Optional<FiniteWorldSettings>> profiles = Profiles.resolver(server.registryAccess(),
						source.regions()::biomeIds, () -> BiomeCatalogs.modClimates(source.regions()));
				JsonObject done = new JsonObject();
				for (JsonElement element : jobs) {
					JsonObject job = element.getAsJsonObject();
					long start = System.nanoTime();
					String name = job.get("name").getAsString();
					FiniteWorldSettings settings = settings(job.getAsJsonObject("settings"), profiles);
					int pixels = job.get("pixels").getAsInt();
					int scale = job.has("scale") ? job.get("scale").getAsInt() : 1;
					PreviewWorld.Picture picture = world.picture(settings, job.get("seed").getAsLong(), pixels);
					writePng(out.resolve(name + ".png"), picture.colors(), pixels, scale);
					writeRaw(out.resolve(name + ".bin"), picture, pixels, (int) Math.round(2.0 * IslandGeometry.of(settings).halfSize()));
					done.addProperty(name, (System.nanoTime() - start) / 1_000_000);
				}
				// The preview's colour of every biome, so that maps drawn from world data can use the same ones.
				JsonObject colors = new JsonObject();
				server.registryAccess().lookupOrThrow(Registries.BIOME).listElements().forEach(biome -> colors.addProperty(
						biome.key().identifier().toString(), String.format("#%06X", SurfaceColors.baseColor(biome) & 0xFFFFFF)));
				Files.writeString(out.resolve("biome-colors.json"), colors.toString());
				Files.writeString(out.resolve("done.json"), done.toString());
				Finisterra.LOGGER.info("Preview export: {} islands written to {}", jobs.size(), out);
			} catch (IOException | RuntimeException e) {
				Finisterra.LOGGER.error("Preview export failed", e);
			}
		}

		/**
		 * The job's settings as a config file gives them to new worlds, also from a profile; without one, a worldgen version
		 * given stays, for older worlds.
		 */
		private static FiniteWorldSettings settings(JsonObject fields, Function<String, Optional<FiniteWorldSettings>> profiles) {
			JsonObject json = fields == null ? new JsonObject() : fields.deepCopy();
			if (json.has("profile")) {
				return ServerConfig.parse(json, "preview job", profiles);
			}
			JsonElement version = json.get(FiniteWorldSettings.WORLDGEN_VERSION);
			ServerConfig.addMissingDefaults(json);
			if (version != null) {
				json.add(FiniteWorldSettings.WORLDGEN_VERSION, version);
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

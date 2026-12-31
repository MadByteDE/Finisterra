package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.density.ClimateFunction;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandPicture;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * A world about to be created, for the island preview: the terrain and layout it will have, without generating chunks.
 *
 * @param source     the world's biome source, used with other settings
 * @param vanilla    the world's own noise settings, before the island replaces their climate
 * @param registries of the world being created
 */
public record PreviewWorld(FiniteBiomeSource source, NoiseGeneratorSettings vanilla, HolderLookup.Provider registries) {
	/** Above the ground no cave spot applies; below hills at sea level the lookup would choose caves. */
	private static final int SURFACE_Y = 256;

	/**
	 * Per pixel, row by row over the whole world.
	 *
	 * @param biomes  surface biomes
	 * @param heights estimated ground height above the sea in blocks
	 */
	public record Surface(List<Holder<Biome>> biomes, float[] heights) {
	}

	/**
	 * Per pixel, row by row.
	 *
	 * @param outline the outline's colours
	 * @param surface the sampled surface
	 * @param colors  the colours drawn from both
	 */
	public record Picture(int[] outline, Surface surface, int[] colors) {
	}

	public Picture picture(FiniteWorldSettings settings, long seed, int pixels) {
		IslandGeometry geometry = IslandGeometry.of(settings);
		int[] outline = IslandPicture.colors(geometry.withCoastSeed(ClimateFunction.coastSeed(seed)), pixels);
		Surface surface = sample(settings, seed, pixels);
		return new Picture(outline, surface, SurfaceColors.of(surface, outline, pixels, 2.0 * geometry.halfSize() / pixels));
	}

	public Surface sample(FiniteWorldSettings settings, long seed, int pixels) {
		FiniteBiomeSource island = source.withSettings(settings);
		NoiseGeneratorSettings finite = FiniteNoiseSettings.apply(vanilla, island.layouts(), settings.worldgenVersion());
		RandomState state = VersionCompat.randomState(finite, registries, seed);
		Climate.Sampler sampler = VersionCompat.cachingClimateSampler(state);
		double size = 2.0 * IslandGeometry.of(settings).halfSize();
		int quartY = QuartPos.fromBlock(SURFACE_Y);
		Climate.TargetPoint[] points = new Climate.TargetPoint[pixels * pixels];
		for (int pixel = 0; pixel < points.length; pixel++) {
			Climate.TargetPoint point = sampler.sample(quart(pixel % pixels, pixels, size), quartY, quart(pixel / pixels, pixels, size));
			// At the ground's depth: some mod biomes are placed by depth and fill the air high above the surface.
			points[pixel] = new Climate.TargetPoint(point.temperature(), point.humidity(), point.continentalness(), point.erosion(), 0L,
					point.weirdness());
		}
		// Compiling the climate created the layout.
		BiomeLayout layout = island.layouts().current().orElseThrow();
		List<Holder<Biome>> biomes = new ArrayList<>(points.length);
		float[] heights = new float[points.length];
		for (int pixel = 0; pixel < points.length; pixel++) {
			Climate.TargetPoint point = points[pixel];
			biomes.add(island.biomeAt(quart(pixel % pixels, pixels, size), quartY, quart(pixel / pixels, pixels, size), point));
			heights[pixel] = layout.surface().blocks(Climate.unquantizeCoord(point.continentalness()), Climate.unquantizeCoord(point.erosion()),
					Climate.unquantizeCoord(point.weirdness()));
		}
		return new Surface(List.copyOf(biomes), heights);
	}

	/** The quart at the middle of a pixel, as {@code IslandPicture} places them. */
	private static int quart(int pixel, int pixels, double size) {
		return QuartPos.fromBlock((int) Math.floor((pixel + 0.5) * size / pixels - size / 2.0));
	}
}

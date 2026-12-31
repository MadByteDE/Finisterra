package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import de.madbyte.finisterra.ServerTexts;
import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeKind;
import de.madbyte.finisterra.worldgen.SurfaceColors;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/**
 * Weather and colours of a biome from its own data, which biomes of mods have too.
 *
 * @param kind          section of the biome list
 * @param ground        colour of bare ground (sand, terracotta, gravel), shown instead of grass and leaves
 * @param caveColor     typical colour of a vanilla cave, which biome data does not tell
 * @param grass         colour of the grass
 * @param foliage       colour of the leaves
 * @param water         colour of the water
 * @param temperature   level; empty for oceans, which share one base temperature
 * @param snow          whether it snows at sea level
 * @param snowLine      height above which snow lies, where it lies only on the heights
 * @param precipitation whether it rains or snows at all
 */
record BiomeLook(BiomeKind kind, OptionalInt ground, OptionalInt caveColor, int grass, int foliage, int water, OptionalInt temperature,
		boolean snow, OptionalInt snowLine, boolean precipitation) {
	/** Vanilla's snow line at sea level first; the others split the usual temperatures into words. */
	private static final float[] TEMPERATURE_BOUNDS = {0.15F, 0.5F, 0.9F, 1.5F};
	private static final String[] TEMPERATURES = {"cold", "cool", "mild", "warm", "hot"};
	/** Paler than the weather symbols. */
	private static final int[] TEMPERATURE_COLORS = {0x9FC3E8, 0xB8CCD8, 0xC8DCB4, 0xE8C39A, 0xE8A08C};
	private static final int LUSH = 0x6A8A3A;
	private static final Map<String, Integer> CAVE_COLORS = Map.of("minecraft:dripstone_caves", 0x866043, "minecraft:lush_caves", LUSH,
			"minecraft:deep_dark", 0x1D4B53, "minecraft:ice_caves", 0xA9C8F0, "minecraft:sulfur_caves", 0xC9B23A);
	/** Lush caves of mods join it. */
	private static final TagKey<Biome> IS_LUSH = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", "is_lush"));
	private static final int GRAVEL = 0x8A8580;
	private static final int SNOW = 0xE0F0FF;
	/** Vanilla cools the air from sea level + 17 by 0.05 per 40 blocks; snow lines above the usual heights are left out. */
	private static final int COOLING_START = 80;
	private static final float BLOCKS_PER_DEGREE = 800.0F;
	private static final int HIGHEST_SNOW_LINE = 256;

	static Optional<BiomeLook> of(HolderLookup.Provider registries, String id, BiomeKind kind) {
		return registries.lookupOrThrow(Registries.BIOME).get(ResourceKey.create(Registries.BIOME, Identifier.parse(id))).map(holder -> {
			Biome biome = holder.value();
			OptionalInt caveColor = CAVE_COLORS.containsKey(id) ? OptionalInt.of(CAVE_COLORS.get(id))
					: holder.is(IS_LUSH) ? OptionalInt.of(LUSH) : OptionalInt.empty();
			// No tag tells gravel: vanilla's gravelly hills are about half gravel, gravel beaches of mods carry only the beach tag.
			OptionalInt ground = id.contains("gravel") ? OptionalInt.of(GRAVEL) : SurfaceColors.bareGround(holder);
			float base = biome.getBaseTemperature();
			OptionalInt level = kind == BiomeKind.OCEAN ? OptionalInt.empty() : OptionalInt.of(temperatureLevel(base));
			boolean snow = base < TEMPERATURE_BOUNDS[0];
			int line = COOLING_START + Math.round((base - TEMPERATURE_BOUNDS[0]) * BLOCKS_PER_DEGREE / 10.0F) * 10;
			OptionalInt snowLine = !snow && biome.hasPrecipitation() && line <= HIGHEST_SNOW_LINE ? OptionalInt.of(line) : OptionalInt.empty();
			int foliage = SurfaceColors.fixedLeaves(holder).orElse(biome.getFoliageColor());
			return new BiomeLook(kind, ground, caveColor, biome.getGrassColor(0.0, 0.0), foliage, biome.getWaterColor(), level,
					snow, snowLine, biome.hasPrecipitation());
		});
	}

	/** For the island preview under the mouse: the name above weather and colours. */
	static List<Component> hoverLines(HolderLookup.Provider registries, Holder<Biome> biome, BiomeCatalog catalog) {
		String id = biome.unwrapKey().map(key -> key.identifier().toString()).orElse("");
		List<Component> lines = new ArrayList<>(List.of(ServerTexts.biomeName(id)));
		of(registries, id, catalog.kind(id)).ifPresent(look -> lines.addAll(look.lines()));
		lines.add(Component.translatable(KEY + "preview.click").withColor(ScreenOptions.MUTED));
		return lines;
	}

	List<Component> lines() {
		List<Component> lines = new ArrayList<>();
		if (kind != BiomeKind.CAVE) {
			Component word = temperature.isPresent() ? Component.translatable(KEY + "biome_weather." + TEMPERATURES[temperature.getAsInt()])
					.withColor(TEMPERATURE_COLORS[temperature.getAsInt()]).append(" ") : Component.empty();
			MutableComponent weather = Component.translatable(KEY + "biome_weather", word, weatherSymbol());
			// On water snow turns to ice.
			if (kind != BiomeKind.OCEAN && (kind != BiomeKind.LINEAR || ground.isPresent())) {
				if (snow) {
					weather.append(" ").append(Component.translatable(KEY + "biome_weather.snowy").withColor(SNOW));
				}
				snowLine.ifPresent(y -> weather.append(" ").append(Component.translatable(KEY + "biome_weather.snow_above", y).withColor(SNOW)));
			}
			lines.add(weather);
		}
		if (kind == BiomeKind.CAVE) {
			caveColor.ifPresent(color -> lines.add(Component.translatable(KEY + "biome_colors.cave", swatch(color))));
		} else if (ground.isPresent()) {
			lines.add(Component.translatable(KEY + "biome_colors.bare", swatch(ground.getAsInt()), swatch(water)));
		} else if (kind == BiomeKind.OCEAN || kind == BiomeKind.LINEAR) {
			lines.add(Component.translatable(KEY + "biome_colors.water", swatch(water)));
		} else {
			lines.add(Component.translatable(KEY + "biome_colors", swatch(grass), swatch(foliage), swatch(water)));
		}
		return lines;
	}

	private static int temperatureLevel(float temperature) {
		int level = 0;
		while (level < TEMPERATURE_BOUNDS.length && temperature >= TEMPERATURE_BOUNDS[level]) {
			level++;
		}
		return level;
	}

	/** Drawn by Unifont as small pixel symbols: no rain, snow, rain. */
	private Component weatherSymbol() {
		if (!precipitation) {
			return Component.literal("☀").withColor(0xFFD040);
		}
		return snow ? Component.literal("❄").withColor(SNOW) : Component.literal("☂").withColor(0x5599FF);
	}

	private static Component swatch(int color) {
		return Component.literal("██").withColor(color & 0xFFFFFF);
	}
}

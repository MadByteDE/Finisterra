package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.worldgen.island.IslandPicture;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import org.jspecify.annotations.Nullable;

/** The island preview's colours: one per kind of surface biome, shaded towards the light in the north-west. */
public final class SurfaceColors {
	private static final Kind CHERRY = new Kind(common("primary_wood_type/cherry"), Biomes.CHERRY_GROVE, 0xFFE6A3C2);
	// Biomes of Terrestria, Regions Unexplored and Oh The Biomes We've Gone whose look their tags miss: leaves of a
	// fixed colour (not tinted by the biome), basalt, red sand.
	private static final Kind SAKURA = new Kind(null, biome("terrestria:sakura_forest"), 0xFFE6A3C2);
	/** Pink, white and yellow trees. */
	private static final Kind SAKURA_GROVE = new Kind(null, biome("biomeswevegone:sakura_grove"), 0xFFD6AB9F);
	private static final Kind JAPANESE_MAPLE = new Kind(null, biome("terrestria:japanese_maple_forest"), 0xFF8C2430);
	private static final Kind OUTBACK = new Kind(null, biome("terrestria:outback"), 0xFFB8652E);
	private static final Kind AUTUMN_MAPLE = new Kind(null, biome("regions_unexplored:autumnal_maple_forest"), 0xFFB0502A);
	private static final Kind MAGNOLIA = new Kind(null, biome("regions_unexplored:magnolia_woodland"), 0xFFD9A3A0);
	/** Fields with a few autumn maples: their leaves, but the colour of fields on the map. */
	private static final Kind PUMPKIN_FIELDS = new Kind(null, biome("regions_unexplored:pumpkin_fields"), 0xFFB0502A);
	/** After the forests: mods tag forests with mushrooms too (blackwood taiga of Regions Unexplored). */
	private static final Kind MUSHROOM = new Kind(common("is_mushroom"), 0xFF9A72AE);
	private static final int SNOW = 0xFFEDF1F4;
	private static final int RIVER = 0xFF4A8CC4;
	/** Close to the deep sea, as warm oceans without a deep variant reach far out and would glare. */
	private static final int SHALLOW_OCEAN = 0xFF3D76AD;
	/** Darkens the sea beyond the outline's sea floor, so the world's roundness shows. */
	private static final float OPEN_OCEAN_LIGHT = 0.62F;
	private static final int RIVER_ICE = 0xFF93B6F4;
	/** Vanilla's bound: snow falls below it at sea level. */
	private static final float SNOW_TEMPERATURE = 0.15F;
	private static final List<Kind> FIXED_LEAVES = List.of(CHERRY, SAKURA, SAKURA_GROVE, JAPANESE_MAPLE, AUTUMN_MAPLE, MAGNOLIA,
			PUMPKIN_FIELDS);
	/** The first kind whose tag a biome has gives its colour; mod biomes join through the same tags. */
	private static final List<Kind> KINDS = List.of(
			new Kind(BiomeTags.IS_RIVER, RIVER),
			new Kind(null, biome("terrestria:volcanic_island"), 0xFF4A4A4E),
			new Kind(BiomeTags.IS_BEACH, 0xFFE3D8A8),
			new Kind(common("is_stony_shores"), 0xFF8E8E8A),
			new Kind(common("is_icy"), 0xFFCDE6F2),
			new Kind(common("is_snowy"), SNOW),
			// Biomes of Oh The Biomes We've Gone: coloured leaves, grassy red rock, dried mud.
			new Kind(null, biome("biomeswevegone:enchanted_tangle"), 0xFF8F74A0),
			new Kind(null, biome("biomeswevegone:red_rock_peaks"), 0xFF856F46),
			new Kind(null, biome("biomeswevegone:ironwood_gour"), 0xFF887457),
			new Kind(BiomeTags.IS_BADLANDS, 0xFFC0683A),
			new Kind(common("is_desert"), 0xFFDDC274),
			Kind.plants(BiomeTags.IS_JUNGLE, 0xFF2E8A21),
			Kind.plants(common("is_swamp"), 0xFF52683A),
			OUTBACK,
			Kind.plants(BiomeTags.IS_SAVANNA, 0xFFA8A454),
			CHERRY,
			SAKURA,
			SAKURA_GROVE,
			JAPANESE_MAPLE,
			AUTUMN_MAPLE,
			MAGNOLIA,
			// Biomes whose other tags give the wrong look: a flower meadow among the mountains, pale and red forests.
			new Kind(null, vanilla("meadow"), 0xFF8FC75E),
			new Kind(common("primary_wood_type/pale_oak"), vanilla("pale_garden"), 0xFFB4B9AC),
			new Kind(null, vanilla("dappled_forest"), 0xFFD9742F),
			new Kind(BiomeTags.IS_MOUNTAIN, 0xFF9A9C94),
			Kind.plants(common("is_windswept"), 0xFF7E8F6E),
			Kind.plants(BiomeTags.IS_TAIGA, 0xFF3D6B4E),
			new Kind(common("is_dark_forest"), Biomes.DARK_FOREST, 0xFF2C5A26),
			new Kind(common("is_birch_forest"), 0xFF7FA84E),
			Kind.plants(common("is_flower_forest"), 0xFF5A9640),
			Kind.plants(BiomeTags.IS_FOREST, 0xFF3F7F34),
			MUSHROOM,
			Kind.plants(common("is_plains"), 0xFF8FBF5A));
	private static final int OTHER_LAND = 0xFF7DAE52;
	/** Vanilla's water colour of plain oceans; other oceans tint the sea by how their water differs from it. */
	private static final int PLAIN_WATER = 0x3F76E4;
	private static final float WATER_TINT = 0.35F;
	/** Pixels to the next ocean biome for the water right at the shore. */
	private static final int SHORE_WATER_PIXELS = 4;
	private static final float LEAF_SHARE = 0.75F;
	/** Few steps of brightness, so that a row keeps long runs of one colour to draw as one rectangle. */
	private static final float[] SHADES = {0.76F, 0.88F, 1.0F, 1.12F};
	private static final double[] RISE_STEPS = {-0.4, -0.15, 0.15};

	/**
	 * @param tag    biome tag of the kind, or null
	 * @param id     for biomes the tags miss or loaders without the tag (1.21.1), or null
	 * @param color  its colour before shading
	 * @param plants whether grass and leaves cover the ground, so that biomes of mods show the hue of theirs
	 */
	private record Kind(@Nullable TagKey<Biome> tag, @Nullable ResourceKey<Biome> id, int color, boolean plants) {
		Kind(@Nullable TagKey<Biome> tag, @Nullable ResourceKey<Biome> id, int color) {
			this(tag, id, color, false);
		}

		Kind(TagKey<Biome> tag, int color) {
			this(tag, null, color);
		}

		static Kind plants(TagKey<Biome> tag, int color) {
			return new Kind(tag, null, color, true);
		}

		boolean matches(Holder<Biome> biome) {
			return tag != null && biome.is(tag) || id != null && biome.is(id);
		}
	}

	/** By id, as older versions lack some of these biomes. */
	private static ResourceKey<Biome> vanilla(String path) {
		return ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(path));
	}

	private static ResourceKey<Biome> biome(String id) {
		return ResourceKey.create(Registries.BIOME, Identifier.parse(id));
	}

	private SurfaceColors() {
	}

	/** The outline tells land, sea and open ocean apart; the sea's colours come from its biomes. */
	static int[] of(PreviewWorld.Surface surface, int[] outline, int pixels, double blocks) {
		int[] colors = new int[outline.length];
		Map<Holder<Biome>, Integer> kindColors = new HashMap<>();
		for (int pixel = 0; pixel < colors.length; pixel++) {
			Holder<Biome> biome = surface.biomes().get(pixel);
			if (biome.is(BiomeTags.IS_OCEAN)) {
				colors[pixel] = outline[pixel] == IslandPicture.OPEN_OCEAN ? scaled(oceanColor(biome), OPEN_OCEAN_LIGHT) : oceanColor(biome);
				continue;
			}
			if (outline[pixel] != IslandPicture.LAND) {
				colors[pixel] = outline[pixel] == IslandPicture.ISLET ? IslandPicture.ISLET : shoreWater(surface.biomes(), pixel, pixels);
				continue;
			}
			int color = kindColors.computeIfAbsent(biome, SurfaceColors::kindColor);
			colors[pixel] = biome.is(BiomeTags.IS_RIVER) ? color : shaded(color, rise(surface.heights(), pixel, pixels) / (blocks * Math.sqrt(2.0)));
		}
		return colors;
	}

	/** The ocean biomes begin some way off the shore; the water before them has the biomes of the land and looks like the ocean beside it. */
	private static int shoreWater(List<Holder<Biome>> biomes, int pixel, int pixels) {
		int column = pixel % pixels;
		for (int distance = 1; distance <= SHORE_WATER_PIXELS; distance++) {
			int[] neighbours = {column >= distance ? pixel - distance : -1, column + distance < pixels ? pixel + distance : -1,
					pixel - distance * pixels, pixel + distance * pixels};
			for (int neighbour : neighbours) {
				if (neighbour >= 0 && neighbour < biomes.size() && biomes.get(neighbour).is(BiomeTags.IS_OCEAN)) {
					return oceanColor(biomes.get(neighbour));
				}
			}
		}
		return SHALLOW_OCEAN;
	}

	/** Before shading. */
	static int baseColor(Holder<Biome> biome) {
		return biome.is(BiomeTags.IS_OCEAN) ? oceanColor(biome) : kindColor(biome);
	}

	private static int oceanColor(Holder<Biome> biome) {
		return tinted(biome.is(BiomeTags.IS_DEEP_OCEAN) ? IslandPicture.SEA_FLOOR : SHALLOW_OCEAN, biome.value().getWaterColor());
	}

	/** Keeps the sea's depth and shifts part of the way towards the ocean's water colour. */
	private static int tinted(int color, int water) {
		int tinted = 0xFF000000;
		for (int shift = 16; shift >= 0; shift -= 8) {
			float ratio = (float) ((water >> shift) & 0xFF) / ((PLAIN_WATER >> shift) & 0xFF);
			int channel = Math.round(((color >> shift) & 0xFF) * (1.0F + WATER_TINT * (ratio - 1.0F)));
			tinted |= Math.min(255, channel) << shift;
		}
		return tinted;
	}

	/** For biomes with bare ground (sand, terracotta, stone, mycelium), which show no grass or trees. */
	public static OptionalInt bareGround(Holder<Biome> biome) {
		boolean bare = biome.is(BiomeTags.IS_BEACH) || biome.is(common("is_stony_shores")) || biome.is(BiomeTags.IS_BADLANDS)
				|| biome.is(common("is_desert")) || kind(biome) == MUSHROOM || OUTBACK.matches(biome);
		return bare ? OptionalInt.of(kindColor(biome) & 0xFFFFFF) : OptionalInt.empty();
	}

	/** For leaves the biome does not tint, which show instead of its foliage colour. */
	public static OptionalInt fixedLeaves(Holder<Biome> biome) {
		return FIXED_LEAVES.stream().filter(kind -> kind.matches(biome)).mapToInt(kind -> kind.color() & 0xFFFFFF).findFirst();
	}

	private static int kindColor(Holder<Biome> biome) {
		Kind kind = kind(biome);
		int color = kind == null ? OTHER_LAND : kind.color();
		// Some snowy biomes lack the tag.
		if (biome.value().hasPrecipitation() && biome.value().getBaseTemperature() < SNOW_TEMPERATURE && !biome.is(common("is_icy"))) {
			return biome.is(BiomeTags.IS_RIVER) ? RIVER_ICE : SNOW;
		}
		boolean ofMod = biome.unwrapKey().filter(key -> !key.identifier().getNamespace().equals("minecraft")).isPresent();
		return ofMod && (kind == null || kind.plants()) ? plantColor(biome.value(), color) : color;
	}

	/** The hue of grass and, mostly, leaves, no brighter than the colour of the kind. */
	private static int plantColor(Biome biome, int kindColor) {
		int grass = biome.getGrassColor(0.0, 0.0) & 0xFFFFFF;
		int foliage = biome.getFoliageColor() & 0xFFFFFF;
		// Dedicated servers (PreviewExport) do not load vanilla's colour maps.
		if (grass == 0 || foliage == 0) {
			return kindColor;
		}
		float brightness = brightness(grass) * (1.0F - LEAF_SHARE) + brightness(foliage) * LEAF_SHARE;
		float scale = Math.min(1.0F, brightness(kindColor) / brightness);
		int color = 0xFF000000;
		for (int shift = 16; shift >= 0; shift -= 8) {
			float channel = ((grass >> shift) & 0xFF) * (1.0F - LEAF_SHARE) + ((foliage >> shift) & 0xFF) * LEAF_SHARE;
			color |= Math.round(channel * scale) << shift;
		}
		return color;
	}

	private static float brightness(int color) {
		return 0.299F * ((color >> 16) & 0xFF) + 0.587F * ((color >> 8) & 0xFF) + 0.114F * (color & 0xFF);
	}

	private static @Nullable Kind kind(Holder<Biome> biome) {
		return KINDS.stream().filter(kind -> kind.matches(biome)).findFirst().orElse(null);
	}

	/** Than at the pixel towards the light; ground that rises towards the south-east faces it. */
	private static double rise(float[] heights, int pixel, int pixels) {
		return pixel < pixels || pixel % pixels == 0 ? 0.0 : heights[pixel] - heights[pixel - pixels - 1];
	}

	private static int shaded(int color, double rise) {
		int step = 0;
		while (step < RISE_STEPS.length && rise > RISE_STEPS[step]) {
			step++;
		}
		return scaled(color, SHADES[step]);
	}

	private static int scaled(int color, float light) {
		int red = Math.min(255, Math.round(((color >> 16) & 0xFF) * light));
		int green = Math.min(255, Math.round(((color >> 8) & 0xFF) * light));
		int blue = Math.min(255, Math.round((color & 0xFF) * light));
		return 0xFF000000 | red << 16 | green << 8 | blue;
	}

	private static TagKey<Biome> common(String path) {
		return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", path));
	}
}

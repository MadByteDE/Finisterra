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

/** The island preview's colours: one per kind of surface biome, shaded by the slope towards the light in the north-west. */
public final class SurfaceColors {
	/** The first kind whose tag a biome has gives its colour; mod biomes join through the same tags. */
	private static final List<Kind> KINDS = List.of(
			new Kind(BiomeTags.IS_RIVER, IslandPicture.SHALLOWS),
			new Kind(BiomeTags.IS_BEACH, 0xFFE3D8A8),
			new Kind(common("is_stony_shores"), 0xFF8E8E8A),
			new Kind(common("is_icy"), 0xFFCDE6F2),
			new Kind(common("is_snowy"), 0xFFEDF1F4),
			new Kind(BiomeTags.IS_BADLANDS, 0xFFC0683A),
			new Kind(common("is_desert"), 0xFFDDC274),
			new Kind(BiomeTags.IS_JUNGLE, 0xFF2E8A21),
			new Kind(common("is_mushroom"), 0xFF9A72AE),
			new Kind(common("is_swamp"), 0xFF52683A),
			new Kind(BiomeTags.IS_SAVANNA, 0xFFA8A454),
			new Kind(common("primary_wood_type/cherry"), Biomes.CHERRY_GROVE, 0xFFE6A3C2),
			new Kind(BiomeTags.IS_MOUNTAIN, 0xFF9A9C94),
			new Kind(common("is_windswept"), 0xFF7E8F6E),
			new Kind(BiomeTags.IS_TAIGA, 0xFF3D6B4E),
			new Kind(common("is_dark_forest"), Biomes.DARK_FOREST, 0xFF2C5A26),
			new Kind(common("is_birch_forest"), 0xFF7FA84E),
			new Kind(common("is_flower_forest"), 0xFF5A9640),
			new Kind(BiomeTags.IS_FOREST, 0xFF3F7F34),
			new Kind(common("is_plains"), 0xFF8FBF5A));
	private static final int OTHER_LAND = 0xFF7DAE52;
	/** Vanilla's water colour of plain oceans; other oceans tint the sea by how their water differs from it. */
	private static final int PLAIN_WATER = 0x3F76E4;
	private static final float WATER_TINT = 0.5F;
	/** Few steps of brightness, so that a row keeps long runs of one colour to draw as one rectangle. */
	private static final float[] SHADES = {0.76F, 0.88F, 1.0F, 1.12F};
	private static final double[] RISE_STEPS = {-0.4, -0.15, 0.15};

	/** @param vanilla a vanilla biome of the kind, for Minecraft versions whose loaders lack the tag (1.21.1), or null */
	private record Kind(TagKey<Biome> tag, ResourceKey<Biome> vanilla, int color) {
		Kind(TagKey<Biome> tag, int color) {
			this(tag, null, color);
		}

		boolean matches(Holder<Biome> biome) {
			return biome.is(tag) || vanilla != null && biome.is(vanilla);
		}
	}

	private SurfaceColors() {
	}

	/**
	 * @param outline the outline's colours of the same pixels; the sea keeps them
	 * @param blocks  the width of a pixel in blocks
	 */
	static int[] of(PreviewWorld.Surface surface, int[] outline, int pixels, double blocks) {
		int[] colors = new int[outline.length];
		Map<Holder<Biome>, Integer> kindColors = new HashMap<>();
		for (int pixel = 0; pixel < colors.length; pixel++) {
			Holder<Biome> biome = surface.biomes().get(pixel);
			// The ocean biomes begin some way off the shore; the band before them lies under water with the biomes of the land.
			if (outline[pixel] != IslandPicture.LAND) {
				colors[pixel] = biome.is(BiomeTags.IS_OCEAN) ? tinted(outline[pixel], biome.value().getWaterColor()) : outline[pixel];
				continue;
			}
			if (biome.is(BiomeTags.IS_OCEAN)) {
				colors[pixel] = tinted(IslandPicture.SHALLOWS, biome.value().getWaterColor());
				continue;
			}
			int color = kindColors.computeIfAbsent(biome, SurfaceColors::kindColor);
			colors[pixel] = color == IslandPicture.SHALLOWS ? color : shaded(color, rise(surface.heights(), pixel, pixels) / (blocks * Math.sqrt(2.0)));
		}
		return colors;
	}

	/** A biome's colour before shading; oceans as the shallows tinted by their water. */
	static int baseColor(Holder<Biome> biome) {
		return biome.is(BiomeTags.IS_OCEAN) ? tinted(IslandPicture.SHALLOWS, biome.value().getWaterColor()) : kindColor(biome);
	}

	/** The sea's colour, keeping its depth, shifted part of the way towards the ocean's water colour. */
	private static int tinted(int color, int water) {
		int tinted = 0xFF000000;
		for (int shift = 16; shift >= 0; shift -= 8) {
			float ratio = (float) ((water >> shift) & 0xFF) / ((PLAIN_WATER >> shift) & 0xFF);
			int channel = Math.round(((color >> shift) & 0xFF) * (1.0F + WATER_TINT * (ratio - 1.0F)));
			tinted |= Math.min(255, channel) << shift;
		}
		return tinted;
	}

	/** For the settings screen: the colour of biomes with bare ground (sand, terracotta, stone), which show no grass or trees. */
	public static OptionalInt bareGround(Holder<Biome> biome) {
		boolean bare = biome.is(BiomeTags.IS_BEACH) || biome.is(common("is_stony_shores")) || biome.is(BiomeTags.IS_BADLANDS)
				|| biome.is(common("is_desert"));
		return bare ? OptionalInt.of(kindColor(biome) & 0xFFFFFF) : OptionalInt.empty();
	}

	private static int kindColor(Holder<Biome> biome) {
		return KINDS.stream().filter(kind -> kind.matches(biome)).findFirst().map(Kind::color).orElse(OTHER_LAND);
	}

	/** How much higher the ground is than at the pixel towards the light; ground that rises towards the south-east faces it. */
	private static double rise(float[] heights, int pixel, int pixels) {
		return pixel < pixels || pixel % pixels == 0 ? 0.0 : heights[pixel] - heights[pixel - pixels - 1];
	}

	private static int shaded(int color, double rise) {
		int step = 0;
		while (step < RISE_STEPS.length && rise > RISE_STEPS[step]) {
			step++;
		}
		float shade = SHADES[step];
		int red = Math.min(255, Math.round(((color >> 16) & 0xFF) * shade));
		int green = Math.min(255, Math.round(((color >> 8) & 0xFF) * shade));
		int blue = Math.min(255, Math.round((color & 0xFF) * shade));
		return 0xFF000000 | red << 16 | green << 8 | blue;
	}

	private static TagKey<Biome> common(String path) {
		return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", path));
	}
}

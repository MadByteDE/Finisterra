package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The settings of a finite world, fixed when it is created and stored with it.
 *
 * @param islandChunks       mean width and length of the island in chunks, without the ocean margin
 * @param oceanMarginChunks  open ocean between the island and the world edge on each side
 * @param islandRoundness    shape of the outline in percent: 0 a square, 100 a circle
 * @param outlineDeformation how far the outline bulges around the island size, in percent of it; the world grows by it
 * @param headlandReach      how far headlands reach out past the outline, in percent
 */
public record FiniteWorldSettings(int islandChunks, int oceanMarginChunks, int islandRoundness, int outlineDeformation, int headlandReach) {
	public static final int MIN_ISLAND_CHUNKS = 48;
	public static final int MAX_ISLAND_CHUNKS = 512;
	public static final int MIN_OCEAN_MARGIN_CHUNKS = 2;
	public static final int MAX_OCEAN_MARGIN_CHUNKS = 64;
	public static final int MAX_ISLAND_ROUNDNESS = 100;
	public static final int MAX_OUTLINE_DEFORMATION = 50;
	public static final int MAX_HEADLAND_REACH = 200;
	public static final FiniteWorldSettings DEFAULT = new FiniteWorldSettings(96, 16, 75, 25, 100);

	public static final Codec<FiniteWorldSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_ISLAND_CHUNKS, MAX_ISLAND_CHUNKS), "island_size_chunks", DEFAULT.islandChunks)
					.forGetter(FiniteWorldSettings::islandChunks),
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_OCEAN_MARGIN_CHUNKS, MAX_OCEAN_MARGIN_CHUNKS), "ocean_margin_chunks",
					DEFAULT.oceanMarginChunks).forGetter(FiniteWorldSettings::oceanMarginChunks),
			SettingsCodecs.fieldWithDefault(Codec.intRange(0, MAX_ISLAND_ROUNDNESS), "island_roundness", DEFAULT.islandRoundness)
					.forGetter(FiniteWorldSettings::islandRoundness),
			SettingsCodecs.fieldWithDefault(Codec.intRange(0, MAX_OUTLINE_DEFORMATION), "outline_deformation", DEFAULT.outlineDeformation)
					.forGetter(FiniteWorldSettings::outlineDeformation),
			SettingsCodecs.fieldWithDefault(Codec.intRange(0, MAX_HEADLAND_REACH), "headland_reach", DEFAULT.headlandReach)
					.forGetter(FiniteWorldSettings::headlandReach)
	).apply(instance, FiniteWorldSettings::new));

	/**
	 * Width and length of the whole world, the square that wraps. The island size is the mean of the deformed outline,
	 * whose outermost points lie half the deformation beyond it on either side.
	 */
	public int worldChunks() {
		return Math.ceilDiv(islandChunks * (100 + outlineDeformation), 100) + 2 * oceanMarginChunks;
	}

	public int worldBlocks() {
		return worldChunks() * 16;
	}
}

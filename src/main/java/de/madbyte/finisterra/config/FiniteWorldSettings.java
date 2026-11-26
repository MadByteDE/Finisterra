package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The settings of a finite world, fixed when it is created and stored with it.
 *
 * @param islandChunks width and length of the island in chunks, without the ocean margin
 * @param oceanMarginChunks open ocean between the island and the world edge on each side
 */
public record FiniteWorldSettings(int islandChunks, int oceanMarginChunks) {
	public static final int MIN_ISLAND_CHUNKS = 48;
	public static final int MAX_ISLAND_CHUNKS = 512;
	public static final int MIN_OCEAN_MARGIN_CHUNKS = 2;
	public static final int MAX_OCEAN_MARGIN_CHUNKS = 64;
	public static final FiniteWorldSettings DEFAULT = new FiniteWorldSettings(96, 16);

	public static final Codec<FiniteWorldSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_ISLAND_CHUNKS, MAX_ISLAND_CHUNKS), "island_size_chunks", DEFAULT.islandChunks)
					.forGetter(FiniteWorldSettings::islandChunks),
			SettingsCodecs.fieldWithDefault(Codec.intRange(MIN_OCEAN_MARGIN_CHUNKS, MAX_OCEAN_MARGIN_CHUNKS), "ocean_margin_chunks",
					DEFAULT.oceanMarginChunks).forGetter(FiniteWorldSettings::oceanMarginChunks)
	).apply(instance, FiniteWorldSettings::new));

	/** Width and length of the whole world, the square that wraps. */
	public int worldChunks() {
		return islandChunks + 2 * oceanMarginChunks;
	}
}

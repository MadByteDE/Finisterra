package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import java.util.Optional;

public final class SettingsCodecs {
	private SettingsCodecs() {
	}

	/**
	 * Optional when decoding, but always written when encoding, so that a saved world never depends on a default that a
	 * later version might change.
	 */
	public static <T> MapCodec<T> fieldWithDefault(Codec<T> codec, String name, T defaultValue) {
		return codec.optionalFieldOf(name).xmap(value -> value.orElse(defaultValue), Optional::of);
	}
}

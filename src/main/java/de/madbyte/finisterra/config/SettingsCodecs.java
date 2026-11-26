package de.madbyte.finisterra.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;

import java.util.Arrays;
import java.util.Locale;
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

	/** An enum by its constant names in lower case. */
	public static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
		return Codec.STRING.comapFlatMap(name -> Arrays.stream(type.getEnumConstants())
						.filter(constant -> serializedName(constant).equals(name))
						.findFirst()
						.map(DataResult::success)
						.orElseGet(() -> DataResult.error(() -> "Unknown " + type.getSimpleName() + ": " + name)),
				SettingsCodecs::serializedName);
	}

	public static String serializedName(Enum<?> constant) {
		return constant.name().toLowerCase(Locale.ROOT);
	}
}

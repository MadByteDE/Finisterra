package de.madbyte.finisterra.wrap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.config.SettingsCodecs;

/**
 * Whether the world currently wraps. Stored with the overworld, so it survives restarts and can differ from the initial
 * setting.
 */
public record WrapState(boolean enabled) {
	public static final Codec<WrapState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SettingsCodecs.fieldWithDefault(Codec.BOOL, "enabled", true).forGetter(WrapState::enabled)
	).apply(instance, WrapState::new));
}

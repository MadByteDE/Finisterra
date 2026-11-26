package de.madbyte.finisterra;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Translatable texts that the server sends to players. Clients without the mod lack its language files and would show
 * the bare key, so every text carries the English one from the mod's own {@code en_us.json} as fallback.
 */
public final class ServerTexts {
	private static final String ENGLISH = "/assets/" + Finisterra.MOD_ID + "/lang/en_us.json";

	private ServerTexts() {
	}

	public static MutableComponent translatable(String key, Object... args) {
		return Component.translatableWithFallback(key, English.TEXTS.get(key), args);
	}

	/** Loaded on first use; a missing file only drops the fallback. */
	private static final class English {
		static final Map<String, String> TEXTS = load();

		private static Map<String, String> load() {
			Map<String, String> texts = new HashMap<>();
			try (InputStream stream = ServerTexts.class.getResourceAsStream(ENGLISH)) {
				if (stream == null) {
					Finisterra.LOGGER.warn("Missing {}, players without the mod will see untranslated texts", ENGLISH);
					return texts;
				}
				JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()
						.forEach(entry -> texts.put(entry.getKey(), entry.getValue().getAsString()));
			} catch (IOException | RuntimeException exception) {
				Finisterra.LOGGER.warn("Could not read {}, players without the mod will see untranslated texts", ENGLISH, exception);
			}
			return texts;
		}
	}
}

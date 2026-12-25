package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.SettingsCodecs;

import dev.isxander.yacl3.api.Binding;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.ControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.gui.YACLScreen;
import dev.isxander.yacl3.gui.controllers.LabelController;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Builders for the options of the settings screen; texts under {@code finisterra.screen.<setting>}. */
final class ScreenOptions {
	static final String KEY = "finisterra.screen.";
	/** Grey of secondary text. */
	static final int MUTED = 0xA0A0A0;

	private ScreenOptions() {
	}

	/** 26.x moved showing a screen to the game's GUI. */
	static void show(Screen screen) {
		//? if >=26.1 {
		Minecraft.getInstance().gui.setScreen(screen);
		//?} else {
		/*Minecraft.getInstance().setScreen(screen);
		*///?}
	}

	/** A screen of a few options under its title; it saves nothing itself. */
	static Screen subScreen(Component title, List<? extends Option<?>> options, Screen parent) {
		return YetAnotherConfigLib.createBuilder()
				.title(title)
				.category(ConfigCategory.createBuilder().name(title).options(options).build())
				.save(() -> {
				})
				.build()
				.generateScreen(parent);
	}

	static <T> Option<T> option(String setting, Binding<T> binding, Function<Option<T>, ControllerBuilder<T>> controller, IslandPreview preview) {
		return ScreenOptions.<T>builder(setting, preview).binding(binding).controller(controller).build();
	}

	/** An option with the setting's name and description, for those that need more than {@link #option} takes. */
	static <T> Option.Builder<T> builder(String setting, IslandPreview preview) {
		return Option.<T>createBuilder()
				.name(Component.translatable(KEY + setting))
				.description(description(preview, Component.translatable(KEY + setting + ".description")));
	}

	/** A button with the text beside it, usually none. */
	static ButtonOption button(String setting, Component text, BiConsumer<YACLScreen, ButtonOption> action, IslandPreview preview) {
		return ButtonOption.createBuilder()
				.name(Component.translatable(KEY + setting))
				.text(text)
				.description(description(preview, Component.translatable(KEY + setting + ".description")))
				.action(action)
				.build();
	}

	/** Text lines below the island preview, which shrinks to leave them room; the lines may still change. */
	static OptionDescription description(IslandPreview preview, Component... lines) {
		// Joined as YACL joins them; the preview draws the text, YACL gets none (its narrator then reads only the name).
		MutableComponent text = Component.empty();
		for (int line = 0; line < lines.length; line++) {
			text.append(lines[line]);
			if (line < lines.length - 1) {
				text.append("\n");
			}
		}
		return OptionDescription.createBuilder().customImage(preview.fitting(text)).build();
	}

	static <T extends Enum<T>> Option<T> enumOption(String setting, Class<T> type, Binding<T> binding, IslandPreview preview) {
		return option(setting, binding, option -> EnumControllerBuilder.create(option).enumClass(type)
				.formatValue(value -> valueText(setting, value)), preview);
	}

	/** A value's own text if it has one, otherwise the shared text of its level ({@code level.<name>}, e.g. more, far more). */
	static Component valueText(String setting, Enum<?> value) {
		String name = SettingsCodecs.serializedName(value);
		String own = KEY + setting + "." + name;
		return Component.translatable(Language.getInstance().has(own) ? own : KEY + "level." + name);
	}

	/**
	 * A line of text with a description. Value and binding change together, so YACL never counts it as an unsaved change
	 * (an instant state counts every value other than the first one).
	 */
	record Label(Option<Component> option, Component[] text) {
		static Label of(Component initial, OptionDescription description) {
			Component[] text = {initial};
			Option<Component> option = Option.<Component>createBuilder()
					.name(initial)
					.description(description)
					.binding(initial, () -> text[0], value -> text[0] = value)
					.customController(LabelController::new)
					.build();
			return new Label(option, text);
		}

		void set(Component value) {
			text[0] = value;
			option.requestSet(value);
		}
	}
}

package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.SettingsCodecs;

import dev.isxander.yacl3.api.Binding;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.controller.ControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.gui.controllers.LabelController;
import dev.isxander.yacl3.gui.image.ImageRenderer;

import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

/** Builders for the options of the settings screen; texts under {@code finisterra.screen.<setting>}. */
final class ScreenOptions {
	static final String KEY = "finisterra.screen.";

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

	static <T> Option<T> option(String setting, Binding<T> binding, Function<Option<T>, ControllerBuilder<T>> controller) {
		return option(setting, binding, controller, null);
	}

	/** @param image shown above the description, or null */
	static <T> Option<T> option(String setting, Binding<T> binding, Function<Option<T>, ControllerBuilder<T>> controller,
			@Nullable ImageRenderer image) {
		return Option.<T>createBuilder()
				.name(Component.translatable(KEY + setting))
				.description(description(Component.translatable(KEY + setting + ".description"), image))
				.binding(binding)
				.controller(controller)
				.build();
	}

	static OptionDescription description(Component text, @Nullable ImageRenderer image) {
		OptionDescription.Builder description = OptionDescription.createBuilder().text(text);
		if (image != null) {
			description.customImage(image);
		}
		return description.build();
	}

	static <T extends Enum<T>> Option<T> enumOption(String setting, Class<T> type, Binding<T> binding) {
		return option(setting, binding, option -> EnumControllerBuilder.create(option).enumClass(type)
				.formatValue(value -> valueText(setting, value)));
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

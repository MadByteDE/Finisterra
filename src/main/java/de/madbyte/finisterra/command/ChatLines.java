package de.madbyte.finisterra.command;

import de.madbyte.finisterra.VersionCompat;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Building blocks of the command output: a bold colored label per line, values separated by grey dots, details on hover,
 * commands on click, and an estimate of what fits onto one line of the chat.
 */
final class ChatLines {
	/** The chat's default width in pixels. */
	static final int CHAT_WIDTH = 320;
	static final int SEPARATOR_WIDTH = 11;

	private ChatLines() {
	}

	/** {@code label: value · value}. */
	static MutableComponent line(Component label, ChatFormatting color, List<? extends Component> values) {
		return Component.empty().append(label.copy().withStyle(color, ChatFormatting.BOLD)).append(": ").append(joined(values));
	}

	static MutableComponent joined(List<? extends Component> values) {
		MutableComponent joined = Component.empty();
		for (int i = 0; i < values.size(); i++) {
			joined.append(i > 0 ? Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY) : Component.empty()).append(values.get(i));
		}
		return joined;
	}

	static MutableComponent withDetails(Component text, Component details) {
		return text.copy().withStyle(style -> style.withHoverEvent(VersionCompat.showText(details)));
	}

	static MutableComponent suggesting(Component text, String command) {
		return text.copy().withStyle(style -> style.withClickEvent(VersionCompat.suggestCommand(command)));
	}

	static MutableComponent muted(Component text) {
		return text.copy().withStyle(ChatFormatting.GRAY);
	}

	static MutableComponent hint(Component text) {
		return text.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
	}

	/**
	 * Width in pixels in the default font, estimated, as the server does not know the font: most glyphs are 5 pixels plus
	 * 1 of spacing, a few are narrower; bold adds 1 per glyph.
	 */
	static int width(String text, boolean bold) {
		int width = bold ? text.length() : 0;
		for (char c : text.toCharArray()) {
			width += switch (c) {
				case 'i', 'l', '!', '.', ',', ':', ';', '|', '\'', '·' -> 2;
				case 't', 'I', ' ', '[', ']' -> 4;
				case 'f', 'k', '<', '>', '(', ')' -> 5;
				default -> 6;
			};
		}
		return width;
	}
}

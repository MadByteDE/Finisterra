package de.madbyte.finisterra;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Chat messages of the mod start with {@code [Finisterra] }, the name in the colors of the logo. */
public final class ChatMessages {
	public static final int LOGO_LIGHT = 0xF6E024;
	public static final int LOGO_DARK = 0xBC9B1D;
	private static final int BRACKET_COLOR = 0x5A6B70;
	private static final Component PREFIX = Component.empty()
			.append(Component.literal("[").withColor(BRACKET_COLOR))
			.append(inLogoColors("Finisterra"))
			.append(Component.literal("] ").withColor(BRACKET_COLOR));

	private ChatMessages() {
	}

	/** The prefix keeps its own colors, even inside a message styled as a whole (red command failures). */
	public static MutableComponent prefixed(Component message) {
		return Component.empty().append(PREFIX).append(message);
	}

	/** A notice of its own, e.g. on joining; the blank line sets it apart from the notices of other mods that often follow. */
	public static void sendNotice(ServerPlayer player, Component message) {
		player.sendSystemMessage(prefixed(message));
		player.sendSystemMessage(Component.empty());
	}

	/** Operators, and the owner of a singleplayer world even without cheats: vanilla counts them only with cheats. */
	public static boolean decidesOnTheWorld(ServerPlayer player, MinecraftServer server) {
		return VersionCompat.isGamemaster(player) || VersionCompat.isSingleplayerOwner(server, player);
	}

	private static MutableComponent inLogoColors(String text) {
		MutableComponent colored = Component.empty();
		for (int i = 0; i < text.length(); i++) {
			float t = (float) i / (text.length() - 1);
			colored.append(Component.literal(text.substring(i, i + 1)).withColor(mix(LOGO_LIGHT, LOGO_DARK, t)));
		}
		return colored;
	}

	private static int mix(int from, int to, float t) {
		int color = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			int a = from >> shift & 0xFF;
			int b = to >> shift & 0xFF;
			color |= Math.round(a + (b - a) * t) << shift;
		}
		return color;
	}
}

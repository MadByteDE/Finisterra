package de.madbyte.finisterra.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import de.madbyte.finisterra.ChatMessages;
import de.madbyte.finisterra.ServerTexts;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.wrap.WorldWrap;
import de.madbyte.finisterra.wrap.WrapState;

import java.util.Optional;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /finisterra info} shows the settings of the world, {@code biomes} its biome shares, {@code wrapping [on|off]}
 * shows or switches wrapping, and {@code devmode on|off} equips operators for exploring.
 */
public final class FinisterraCommand {
	private FinisterraCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("finisterra")
				.then(Commands.literal("info").executes(context -> InfoReport.send(context.getSource())))
				.then(Commands.literal("biomes").executes(context -> BiomeReport.send(context.getSource())))
				.then(Commands.literal("wrapping")
						.executes(FinisterraCommand::wrapping)
						.then(Commands.literal("on").requires(VersionCompat.gamemasters()).executes(context -> setWrapping(context, true)))
						.then(Commands.literal("off").requires(VersionCompat.gamemasters()).executes(context -> setWrapping(context, false))))
				.then(Commands.literal("devmode").requires(VersionCompat.gamemasters())
						.then(Commands.literal("on").executes(context -> setDevMode(context, true)))
						.then(Commands.literal("off").executes(context -> setDevMode(context, false)))));
	}

	private static int wrapping(CommandContext<CommandSourceStack> context) {
		Optional<WrapState> state = WorldWrap.state(context.getSource().getServer());
		if (state.isEmpty()) {
			return notFinite(context.getSource());
		}
		boolean enabled = state.get().enabled();
		sendSuccess(context.getSource(), ServerTexts.translatable("commands.finisterra.wrapping.status." + (enabled ? "on" : "off")), false);
		return enabled ? 1 : 0;
	}

	private static int setWrapping(CommandContext<CommandSourceStack> context, boolean enable) {
		if (!WorldWrap.setByOperator(context.getSource().getServer(), enable)) {
			return notFinite(context.getSource());
		}
		sendSuccess(context.getSource(), ServerTexts.translatable("commands.finisterra.wrapping." + (enable ? "enabled" : "disabled")), true);
		return 1;
	}

	private static int setDevMode(CommandContext<CommandSourceStack> context, boolean enable) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		if (enable) {
			DevMode.enable(player);
		} else {
			DevMode.disable(player);
		}
		sendSuccess(context.getSource(), ServerTexts.translatable("commands.finisterra.devmode." + (enable ? "on" : "off")), false);
		return 1;
	}

	static Optional<FiniteBiomeSource> finiteBiomeSource(CommandSourceStack source) {
		return source.getServer().overworld().getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource finite
				? Optional.of(finite)
				: Optional.empty();
	}

	static int notFinite(CommandSourceStack source) {
		source.sendFailure(ChatMessages.prefixed(ServerTexts.translatable("commands.finisterra.not_finite")));
		return 0;
	}

	static void sendSuccess(CommandSourceStack source, Component message, boolean broadcastToOps) {
		source.sendSuccess(() -> ChatMessages.prefixed(message), broadcastToOps);
	}

	/** A line that continues the previous one: without the prefix, indented by a space. */
	static void sendLine(CommandSourceStack source, Component line) {
		source.sendSuccess(() -> Component.literal(" ").append(line), false);
	}
}

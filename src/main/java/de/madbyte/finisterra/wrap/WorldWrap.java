package de.madbyte.finisterra.wrap;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.world.FiniteWorldBorder;
import de.madbyte.finisterra.world.WorldBounds;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Entry point of the wrapping: only levels of a {@link FiniteBiomeSource} wrap, and only while it is enabled ({@link WrapState}). */
public final class WorldWrap {
	public static final Identifier STATE = Finisterra.id("wrap_state");

	private WorldWrap() {
	}

	/** Creates the state from the initial setting on first start. */
	public static void onServerStarted(MinecraftServer server, FiniteWorldSettings settings) {
		ServerLevel overworld = server.overworld();
		FiniteWorldBorder.apply(overworld, settings, state(overworld, settings).enabled());
	}

	private static WrapState state(ServerLevel overworld, FiniteWorldSettings settings) {
		return Platform.INSTANCE.wrapState(overworld).orElseGet(() -> {
			WrapState initial = new WrapState(settings.wrapping());
			Platform.INSTANCE.setWrapState(overworld, initial);
			return initial;
		});
	}

	/** False if this is not a finite world. */
	public static boolean setByOperator(MinecraftServer server, boolean enable) {
		ServerLevel overworld = server.overworld();
		Optional<FiniteWorldSettings> settings = FiniteBiomeSource.of(server).map(FiniteBiomeSource::settings);
		settings.ifPresent(finite -> {
			Platform.INSTANCE.setWrapState(overworld, new WrapState(enable));
			FiniteWorldBorder.apply(overworld, finite, enable);
		});
		return settings.isPresent();
	}

	/** Empty for other worlds. */
	public static Optional<WrapState> state(MinecraftServer server) {
		return Platform.INSTANCE.wrapState(server.overworld());
	}

	public static boolean isWrapping(ServerLevel level) {
		return Platform.INSTANCE.wrapState(level).map(WrapState::enabled).orElse(false);
	}

	/** Empty unless the level wraps now. */
	private static Optional<WorldBounds> wrappingBounds(ServerLevel level) {
		if (!isWrapping(level)) {
			return Optional.empty();
		}
		return FiniteBiomeSource.settingsOf(level.getChunkSource().getGenerator()).map(settings -> new WorldBounds(settings.worldBlocks()));
	}

	/** Right after a wrap, a client can still report its vehicle on the old side, and singleplayer accepts any vehicle move. */
	public static boolean isMoveAcrossSeam(ServerLevel level, double fromX, double fromZ, double toX, double toZ) {
		return wrappingBounds(level).map(bounds -> Math.abs(toX - fromX) > bounds.halfSize() || Math.abs(toZ - fromZ) > bounds.halfSize())
				.orElse(false);
	}

	public static void onLevelTick(ServerLevel level) {
		wrappingBounds(level).ifPresent(bounds -> {
			EntityWrapper.wrapEntitiesOutside(level, bounds);
			if (level.getGameTime() % BorderChunkPreloader.INTERVAL_TICKS == 0) {
				BorderChunkPreloader.preloadAroundPlayers(level, bounds);
			}
			if (level.getGameTime() % SeamCurtain.INTERVAL_TICKS == 0) {
				SeamCurtain.showToPlayersNearby(level, bounds);
			}
		});
	}
}

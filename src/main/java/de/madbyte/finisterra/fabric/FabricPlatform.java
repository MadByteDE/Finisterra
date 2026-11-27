package de.madbyte.finisterra.fabric;

import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.wrap.WorldWrap;
import de.madbyte.finisterra.wrap.WrapState;

import java.nio.file.Path;
import java.util.Optional;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerLevel;

/** The wrap state is a persistent Fabric attachment: vanilla saved data needs a data fixer type, which mods cannot add. */
public final class FabricPlatform implements Platform {
	private static AttachmentType<WrapState> wrapState;

	/** Persistent attachments must exist before a world loads. */
	static void registerAttachments() {
		wrapState = AttachmentRegistry.create(WorldWrap.STATE, builder -> builder.persistent(WrapState.CODEC));
	}

	@Override
	public boolean isModLoaded(String modId) {
		return FabricLoader.getInstance().isModLoaded(modId);
	}

	@Override
	public Optional<String> modVersion(String modId) {
		return FabricLoader.getInstance().getModContainer(modId).map(mod -> mod.getMetadata().getVersion().getFriendlyString());
	}

	@Override
	public Optional<String> modName(String modId) {
		return FabricLoader.getInstance().getModContainer(modId).map(mod -> mod.getMetadata().getName());
	}

	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public Optional<WrapState> wrapState(ServerLevel level) {
		return Optional.ofNullable(level.getAttached(wrapState));
	}

	@Override
	public void setWrapState(ServerLevel level, WrapState state) {
		level.setAttached(wrapState, state);
	}
}

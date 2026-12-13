package de.madbyte.finisterra.neoforge;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.wrap.WorldWrap;
import de.madbyte.finisterra.wrap.WrapState;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The wrap state is a NeoForge data attachment of the overworld, saved with the level. */
public final class NeoForgePlatform implements Platform {
	static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Finisterra.MOD_ID);
	// The default is never read: the state counts as unset until a level has data, see wrapState.
	//? if >=26.1 {
	private static final Supplier<AttachmentType<WrapState>> WRAP_STATE = ATTACHMENT_TYPES.register(WorldWrap.STATE.getPath(),
			() -> AttachmentType.builder(() -> new WrapState(true)).serialize(WrapState.CODEC.fieldOf("state")).build());
	//?} else {
	/*private static final Supplier<AttachmentType<WrapState>> WRAP_STATE = ATTACHMENT_TYPES.register(WorldWrap.STATE.getPath(),
			() -> AttachmentType.builder(() -> new WrapState(true)).serialize(WrapState.CODEC).build());
	*///?}

	@Override
	public boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}

	@Override
	public Optional<String> modVersion(String modId) {
		return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getVersion().toString());
	}

	@Override
	public Optional<String> modName(String modId) {
		return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getDisplayName());
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public Optional<WrapState> wrapState(ServerLevel level) {
		return level.hasData(WRAP_STATE) ? Optional.of(level.getData(WRAP_STATE)) : Optional.empty();
	}

	@Override
	public void setWrapState(ServerLevel level, WrapState state) {
		level.setData(WRAP_STATE, state);
	}
}

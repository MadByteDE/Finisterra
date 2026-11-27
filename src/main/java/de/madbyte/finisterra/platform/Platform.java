package de.madbyte.finisterra.platform;

import de.madbyte.finisterra.wrap.WrapState;

import java.nio.file.Path;
import java.util.Optional;

import net.minecraft.server.level.ServerLevel;

/**
 * What the loader-independent code needs from the mod loader; events and registrations are wired by the loader packages
 * themselves.
 */
public interface Platform {
	//? if fabric {
	Platform INSTANCE = new de.madbyte.finisterra.fabric.FabricPlatform();
	//?} else {
	/*Platform INSTANCE = new de.madbyte.finisterra.neoforge.NeoForgePlatform();
	*///?}

	boolean isModLoaded(String modId);

	Optional<String> modVersion(String modId);

	/** The display name of a loaded mod, e.g. for the namespace of a biome. */
	Optional<String> modName(String modId);

	Path configDir();

	/** The wrap state stored with a level, empty until it is set the first time. */
	Optional<WrapState> wrapState(ServerLevel level);

	void setWrapState(ServerLevel level, WrapState state);
}

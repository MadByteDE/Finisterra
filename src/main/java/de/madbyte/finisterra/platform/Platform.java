package de.madbyte.finisterra.platform;

import de.madbyte.finisterra.wrap.WrapState;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;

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

	/** The display name of a loaded mod. */
	Optional<String> modName(String modId);

	/** The name to show for a namespace, e.g. of a biome: its mod's name, else the namespace in words ({@code nova_structures}: Nova Structures). */
	default String namespaceName(String namespace) {
		return modName(namespace).orElseGet(() -> Arrays.stream(namespace.split("[_.-]+"))
				.filter(word -> !word.isEmpty())
				.map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
				.collect(Collectors.joining(" ")));
	}

	Path configDir();

	/** The wrap state stored with a level, empty until it is set the first time. */
	Optional<WrapState> wrapState(ServerLevel level);

	void setWrapState(ServerLevel level, WrapState state);
}

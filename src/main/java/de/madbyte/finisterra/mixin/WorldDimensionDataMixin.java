package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.config.ServerConfig;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

//? if >=26.1 {
import net.minecraft.core.HolderLookup;
//?} else {
/*import net.minecraft.core.RegistryAccess;
*///?}
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldDimensions;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A dedicated server creates its world from {@code level-type}; a finite world takes its settings from the server config. */
@Mixin(targets = "net.minecraft.server.dedicated.DedicatedServerProperties$WorldDimensionData")
abstract class WorldDimensionDataMixin {
	@ModifyReturnValue(method = "create", at = @At("RETURN"))
	//? if >=26.1 {
	private WorldDimensions finisterra$applyServerConfig(WorldDimensions dimensions, @Local(argsOnly = true) HolderLookup.Provider registries) {
	//?} else {
	/*private WorldDimensions finisterra$applyServerConfig(WorldDimensions dimensions, @Local(argsOnly = true) RegistryAccess registries) {
	*///?}
		if (!(dimensions.overworld() instanceof NoiseBasedChunkGenerator noise) || !(noise.getBiomeSource() instanceof FiniteBiomeSource source)) {
			return dimensions;
		}
		FiniteBiomeSource configured = source.withSettings(ServerConfig.load(source.biomeIds()));
		return dimensions.replaceOverworldGenerator(registries, new NoiseBasedChunkGenerator(configured, noise.generatorSettings()));
	}
}

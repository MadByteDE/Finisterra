package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import de.madbyte.finisterra.world.NetherPortalExit;
import de.madbyte.finisterra.world.WorldBounds;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.wrap.WorldWrap;
import de.madbyte.finisterra.wrap.WrapState;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Moves the Nether portal exit onto the island; vanilla only clamps it to the world border far outside a wrapping world. */
@Mixin(NetherPortalBlock.class)
abstract class NetherPortalBlockMixin {
	@WrapOperation(
			method = "getPortalDestination",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;clampToBounds(DDD)Lnet/minecraft/core/BlockPos;")
	)
	private BlockPos finisterra$keepExitOnIsland(WorldBorder border, double x, double y, double z, Operation<BlockPos> original,
			ServerLevel currentLevel) {
		if (currentLevel.dimension() != Level.NETHER) {
			return original.call(border, x, y, z);
		}
		ServerLevel overworld = currentLevel.getServer().overworld();
		Optional<BiomeLayout> layout = overworld.getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource source
				? source.layouts().current() : Optional.empty();
		if (layout.isEmpty()) {
			return original.call(border, x, y, z);
		}
		boolean wrapping = WorldWrap.state(currentLevel.getServer()).map(WrapState::enabled).orElse(false);
		WorldBounds.Position exit = NetherPortalExit.inOverworld(layout.get().shape(), wrapping, x, z);
		return original.call(border, exit.x(), y, exit.z());
	}
}

package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.worldgen.BonusChest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.BonusChestFeature;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the bonus chest off the water, see {@link BonusChest}. */
@Mixin(BonusChestFeature.class)
abstract class BonusChestFeatureMixin {
	@ModifyExpressionValue(
			method = "place",
			require = 0,
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/WorldGenLevel;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"
			)
	)
	private BlockPos finisterra$onLand(BlockPos pos, @Local WorldGenLevel level) {
		return BonusChest.onLand(level, pos);
	}
}

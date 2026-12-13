package de.madbyte.finisterra.mixin;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.blending.Blender;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No blending of new chunks towards chunks of older Minecraft versions in finite worlds: their terrain stays the same across
 * versions, so blending only bends the new chunks off it.
 */
@Mixin(Blender.class)
abstract class BlenderMixin {
	@Inject(method = "of", at = @At("HEAD"), cancellable = true)
	private static void finisterra$noBlending(@Nullable WorldGenRegion region, CallbackInfoReturnable<Blender> cir) {
		// As a WorldGenLevel: the region's own getLevel is deprecated.
		WorldGenLevel level = region;
		if (level != null && FiniteBiomeSource.settingsOf(level.getLevel().getChunkSource().getGenerator()).isPresent()) {
			cir.setReturnValue(Blender.empty());
		}
	}
}

package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.IcebergLimitAccess;
import de.madbyte.finisterra.worldgen.SeamFilter;

//? if >26.3 {
import net.minecraft.world.level.levelgen.SurfaceExtensions;
//?} else if >=26.1 {
/*import net.minecraft.world.level.levelgen.material.MaterialSystem;
*///?} else {
/*import net.minecraft.world.level.levelgen.SurfaceSystem;
*///?}

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Shrinks surface icebergs of frozen oceans smoothly towards the ocean margin instead of cutting them off at the seam. */
//? if >26.3 {
@Mixin(SurfaceExtensions.class)
//?} else if >=26.1 {
/*@Mixin(MaterialSystem.class)
*///?} else {
/*@Mixin(SurfaceSystem.class)
*///?}
abstract class SurfaceExtensionsMixin implements IcebergLimitAccess {
	@Unique
	private @Nullable FiniteWorldSettings finisterra$settings;

	@Override
	public void finisterra$limitIcebergs(FiniteWorldSettings settings) {
		finisterra$settings = settings;
	}

	//? if >26.3 {
	@ModifyVariable(method = "extendFrozenOcean", at = @At("STORE"), name = "iceberg")
	//?} else if >=26.1 {
	/*@ModifyVariable(method = "frozenOceanExtension", at = @At("STORE"), name = "iceberg")
	*///?} else {
	/*// 1.21.1 has no local names; the iceberg value is the second double stored.
	@ModifyVariable(method = "frozenOceanExtension", at = @At("STORE"), ordinal = 1)
	*///?}
	private double finisterra$shrinkIcebergsNearMargin(double iceberg,
			@Local(argsOnly = true, ordinal = 1) int blockX, @Local(argsOnly = true, ordinal = 2) int blockZ) {
		return finisterra$settings == null ? iceberg : iceberg * SeamFilter.icebergScale(finisterra$settings, blockX, blockZ);
	}
}

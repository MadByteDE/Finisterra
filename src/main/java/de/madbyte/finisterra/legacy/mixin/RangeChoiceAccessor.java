package de.madbyte.finisterra.legacy.mixin;

import net.minecraft.world.level.levelgen.DensityFunction;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads {@code range_choice}, package-private on 1.21.1, see {@code VersionCompat.rewriteRangeChoices}. */
@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$RangeChoice")
public interface RangeChoiceAccessor {
	@Accessor("input")
	DensityFunction finisterra$input();

	@Accessor("minInclusive")
	double finisterra$minInclusive();

	@Accessor("maxExclusive")
	double finisterra$maxExclusive();

	@Accessor("whenInRange")
	DensityFunction finisterra$whenInRange();

	@Accessor("whenOutOfRange")
	DensityFunction finisterra$whenOutOfRange();
}

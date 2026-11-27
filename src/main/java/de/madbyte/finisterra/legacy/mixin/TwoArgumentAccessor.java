package de.madbyte.finisterra.legacy.mixin;

import net.minecraft.world.level.levelgen.DensityFunction;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads {@code add}, {@code mul}, {@code min} and {@code max} of two functions, package-private on 1.21.1, see {@code VersionCompat.minArguments}. */
@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$Ap2")
public interface TwoArgumentAccessor {
	@Accessor("argument1")
	DensityFunction finisterra$argument1();

	@Accessor("argument2")
	DensityFunction finisterra$argument2();
}

package de.madbyte.finisterra.worldgen.density;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

//? if >=26.1 {
import com.mojang.serialization.MapCodec;
//?} else {
/*import net.minecraft.util.KeyDispatchDataCodec;
*///?}

/** A function that only exists in the router of a running world and is never stored, so it has no codec. */
public interface RuntimeFunction extends DensityFunction {
	@Override
	//? if >=26.1 {
	default MapCodec<? extends DensityFunction> codec() {
	//?} else {
	/*default KeyDispatchDataCodec<? extends DensityFunction> codec() {
	*///?}
		throw new UnsupportedOperationException(getClass().getSimpleName() + " is runtime-only and cannot be serialized");
	}
}

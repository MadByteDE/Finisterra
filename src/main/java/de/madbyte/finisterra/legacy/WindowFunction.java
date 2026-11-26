package de.madbyte.finisterra.legacy;

import de.madbyte.finisterra.worldgen.biome.TerrainWindow;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Samples another function at the island's {@link TerrainWindow}; 1.21.1's counterpart of {@code WindowSampler}. */
public record WindowFunction(DensityFunction input, int shiftX, int shiftZ) implements DensityFunction {
	public static DensityFunction of(DensityFunction input, TerrainWindow window) {
		return window.equals(TerrainWindow.ORIGIN) ? input : new WindowFunction(input, window.x(), window.z());
	}

	@Override
	public double compute(FunctionContext context) {
		// A point context of its own: vanilla's caches only answer for the chunk being filled.
		return input.compute(new SinglePointContext(context.blockX() + shiftX, context.blockY(), context.blockZ() + shiftZ));
	}

	@Override
	public void fillArray(double[] values, ContextProvider provider) {
		for (int i = 0; i < values.length; i++) {
			values[i] = compute(provider.forIndex(i));
		}
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		return visitor.apply(new WindowFunction(input.mapAll(visitor), shiftX, shiftZ));
	}

	@Override
	public double minValue() {
		return input.minValue();
	}

	@Override
	public double maxValue() {
		return input.maxValue();
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("WindowFunction is runtime-only and cannot be serialized");
	}

	/** Cheap: vanilla keeps functions in hash maps while wiring them, and the full hash walks the whole input. */
	@Override
	public int hashCode() {
		return 31 * shiftX + shiftZ;
	}
}

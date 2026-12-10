package de.madbyte.finisterra.legacy;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Stands where vanilla had a registry reference and is wired only once per visitor: 1.21.1 copies and hashes the router
 * for every chunk and height query, and walks a shared function again at each of its uses (the island's climate, offset
 * and factor hold copies of vanilla's splines). Compares by identity. Details: docs/agents/island-shape.md.
 */
public final class WiredOnce implements DensityFunction {
	private final DensityFunction input;
	/** The last visitor of this thread and what it made of this function; a chunk is wired on one thread. */
	private final ThreadLocal<Wired> lastWired = new ThreadLocal<>();

	public WiredOnce(DensityFunction input) {
		this.input = input;
	}

	@Override
	public double compute(FunctionContext context) {
		return input.compute(context);
	}

	@Override
	public void fillArray(double[] values, ContextProvider provider) {
		input.fillArray(values, provider);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		if (visitor instanceof SeededVisitor seeded) {
			return seeded.shared(this, () -> visitor.apply(new WiredOnce(input.mapAll(visitor))));
		}
		Wired last = lastWired.get();
		if (last != null && last.visitor() == visitor) {
			return last.function();
		}
		DensityFunction function = visitor.apply(new WiredOnce(input.mapAll(visitor)));
		lastWired.set(new Wired(visitor, function));
		return function;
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
		throw new UnsupportedOperationException("WiredOnce is runtime-only and cannot be serialized");
	}

	private record Wired(Visitor visitor, DensityFunction function) {
	}
}

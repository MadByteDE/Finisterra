package de.madbyte.finisterra.legacy;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Stands where vanilla had a registry reference and is wired only once per visitor: 1.21.1 copies and hashes the router
 * for every chunk and height query, and walks a shared function again at each of its uses (the island's climate, offset
 * and factor hold copies of vanilla's splines). Compares by identity. Details: docs/agents/island-shape.md.
 */
public final class WiredOnce implements DensityFunction {
	/**
	 * The last visitor of this thread and what it made of each function; a chunk is wired on one thread. One for all
	 * instances: a thread-local per instance would keep every wired copy, as its value leads back to its own key.
	 */
	private static final ThreadLocal<Wiring> LAST_WIRING = new ThreadLocal<>();

	private final DensityFunction input;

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
		Wiring wiring = LAST_WIRING.get();
		if (wiring == null || wiring.visitor() != visitor) {
			wiring = new Wiring(visitor, new IdentityHashMap<>());
			LAST_WIRING.set(wiring);
		}
		// Not computeIfAbsent: the input may hold further instances, wired into the same map.
		DensityFunction function = wiring.functions().get(this);
		if (function == null) {
			function = visitor.apply(new WiredOnce(input.mapAll(visitor)));
			wiring.functions().put(this, function);
		}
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

	private record Wiring(Visitor visitor, Map<WiredOnce, DensityFunction> functions) {
	}
}

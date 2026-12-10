package de.madbyte.finisterra.legacy;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

/**
 * The visitor that wires a noise router to a world seed, with the seed's random factory: 1.21.1's counterpart of the
 * compile context. Finisterra's functions create their seeded form when they see it in {@link DensityFunction#mapAll};
 * see {@code RandomStateMixin}.
 */
public record SeededVisitor(DensityFunction.Visitor delegate, PositionalRandomFactory random, Map<Object, Object> shared)
		implements DensityFunction.Visitor {
	public SeededVisitor(DensityFunction.Visitor delegate, PositionalRandomFactory random) {
		this(delegate, random, new HashMap<>());
	}

	/**
	 * One instance per key for the whole wiring. Each chunk's {@code NoiseChunk} keeps equal parts of the router only once;
	 * seeded parts made anew at every copy of a function never compare equal, so each chunk would keep every copy.
	 */
	@SuppressWarnings("unchecked")
	public <T> T shared(Object key, Supplier<T> create) {
		// Not computeIfAbsent: creating a part may wire nested shared parts.
		Object value = shared.get(key);
		if (value == null) {
			value = create.get();
			shared.put(key, value);
		}
		return (T) value;
	}

	/** A seed derived from the world seed, the same as 26.x's {@code createRandom(id).nextLong()}. */
	public long seed(ResourceLocation id) {
		return random.fromHashOf(id).nextLong();
	}

	@Override
	public DensityFunction apply(DensityFunction function) {
		return delegate.apply(function);
	}

	@Override
	public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder noise) {
		return delegate.visitNoise(noise);
	}
}

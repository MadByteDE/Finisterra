package de.madbyte.finisterra.legacy;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The height above the terrain or the sea at a column on 1.21.1, read from the final density without a noise chunk:
 * {@code getBaseHeight} builds one per column, which wraps the whole router and costs about 5 ms each. The density is
 * wrapped once per thread instead, keeping the per-column parts for the column and the shared parts for the position.
 */
public final class SurfaceProbe {
	private static final int STEP = 16;
	/** The marker types, read from instances: their enum is not public. */
	private static final Object FLAT_CACHE = typeOf(DensityFunctions.flatCache(DensityFunctions.zero()));
	private static final Object CACHE_2D = typeOf(DensityFunctions.cache2d(DensityFunctions.zero()));
	private static final Object CACHE_ONCE = typeOf(DensityFunctions.cacheOnce(DensityFunctions.zero()));
	private static final ThreadLocal<Probe> PROBES = new ThreadLocal<>();

	private SurfaceProbe() {
	}

	public static int height(RandomState state, int x, int z, int minY, int maxY, int seaLevel) {
		DensityFunction density = densityOf(state);
		int air = maxY;
		for (int solid = maxY - 1; solid >= minY; solid -= STEP) {
			if (isSolid(density, x, solid, z)) {
				// Narrows the step down to the top solid block.
				while (air - solid > 1) {
					int middle = (solid + air) >>> 1;
					if (isSolid(density, x, middle, z)) {
						solid = middle;
					} else {
						air = middle;
					}
				}
				return Math.max(solid + 1, seaLevel);
			}
			air = solid;
		}
		return seaLevel;
	}

	private static boolean isSolid(DensityFunction density, int x, int y, int z) {
		return density.compute(new DensityFunction.SinglePointContext(x, y, z)) > 0.0;
	}

	private static DensityFunction densityOf(RandomState state) {
		Probe probe = PROBES.get();
		if (probe == null || probe.state() != state) {
			DensityFunction density = state.router().finalDensity();
			probe = new Probe(state, isPlain(density) ? density.mapAll(SurfaceProbe::memoized) : density);
			PROBES.set(probe);
		}
		return probe.density();
	}

	private static DensityFunction memoized(DensityFunction function) {
		if (function instanceof DensityFunctions.MarkerOrMarked marker) {
			Object type = marker.type();
			if (type == FLAT_CACHE || type == CACHE_2D) {
				return new Memo(marker.wrapped(), false);
			}
			if (type == CACHE_ONCE) {
				return new Memo(marker.wrapped(), true);
			}
		}
		return function;
	}

	/** Optimizing mods compile the router into functions that expect their own caches when mapped; those are fast anyway. */
	private static boolean isPlain(DensityFunction density) {
		String name = density.getClass().getName();
		return name.startsWith("net.minecraft.") || name.startsWith("de.madbyte.finisterra.");
	}

	private static Object typeOf(DensityFunction marker) {
		return ((DensityFunctions.MarkerOrMarked) marker).type();
	}

	private record Probe(RandomState state, DensityFunction density) {
	}

	/** Keeps the last value, for the column or for the position; used by one thread only. */
	private static final class Memo implements DensityFunction {
		private final DensityFunction input;
		private final boolean perPosition;
		private boolean filled;
		private int lastX;
		private int lastY;
		private int lastZ;
		private double value;

		Memo(DensityFunction input, boolean perPosition) {
			this.input = input;
			this.perPosition = perPosition;
		}

		@Override
		public double compute(FunctionContext context) {
			int x = context.blockX();
			int y = perPosition ? context.blockY() : 0;
			int z = context.blockZ();
			if (!filled || x != lastX || y != lastY || z != lastZ) {
				value = input.compute(context);
				lastX = x;
				lastY = y;
				lastZ = z;
				filled = true;
			}
			return value;
		}

		@Override
		public void fillArray(double[] values, ContextProvider provider) {
			provider.fillAllDirectly(values, this);
		}

		@Override
		public DensityFunction mapAll(Visitor visitor) {
			return visitor.apply(new Memo(input.mapAll(visitor), perPosition));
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
			throw new UnsupportedOperationException("SurfaceProbe.Memo is runtime-only and cannot be serialized");
		}
	}
}

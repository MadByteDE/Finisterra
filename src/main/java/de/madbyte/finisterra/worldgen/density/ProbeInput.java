package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.biome.ClimateParameter;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

//? if >=26.1 {
import com.mojang.serialization.MapCodec;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
//?} else {
/*import net.minecraft.util.KeyDispatchDataCodec;
*///?}

/**
 * A climate input of the {@link OffsetProbe} in place of a climate function: continentalness laid out over block x,
 * erosion and weirdness packed into block z, in steps of 1/1024 from -2 to 2. Runtime-only, without a codec.
 */
public record ProbeInput(ClimateParameter parameter) implements DensityFunction {
	private static final float SCALE = 1024.0F;
	private static final int BITS = 12;
	private static final int MASK = (1 << BITS) - 1;
	private static final int CENTER = 1 << BITS - 1;
	private static final float LIMIT = 2.0F;

	static int blockX(float continentalness) {
		return index(continentalness) - CENTER;
	}

	static int blockZ(float erosion, float weirdness) {
		return index(erosion) << BITS | index(weirdness);
	}

	private static int index(float value) {
		return Math.clamp(Math.round(value * SCALE) + CENTER, 0, MASK);
	}

	private float value(int blockX, int blockZ) {
		return switch (parameter) {
			case CONTINENTALNESS -> blockX / SCALE;
			case EROSION -> ((blockZ >> BITS) - CENTER) / SCALE;
			default -> ((blockZ & MASK) - CENTER) / SCALE;
		};
	}

	//? if >=26.1 {
	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(this);
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return this;
	}

	@Override
	public Interval range() {
		return Interval.of(-LIMIT, LIMIT);
	}

	@Override
	public @Axes int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public MapCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("ProbeInput is runtime-only and cannot be serialized");
	}

	private record Sampler(ProbeInput input) implements DensitySampler {
		@Override
		public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
			return input.value(blockX, blockZ);
		}

		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
			DensitySampler.sampleVolumeNaive(context, outputBuffer, volume, this);
		}
	}
	//?} else {
	/*@Override
	public double compute(FunctionContext context) {
		return value(context.blockX(), context.blockZ());
	}

	@Override
	public void fillArray(double[] values, ContextProvider provider) {
		provider.fillAllDirectly(values, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		return visitor.apply(this);
	}

	@Override
	public double minValue() {
		return -LIMIT;
	}

	@Override
	public double maxValue() {
		return LIMIT;
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("ProbeInput is runtime-only and cannot be serialized");
	}
	*///?}
}

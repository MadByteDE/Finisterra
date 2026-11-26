package de.madbyte.finisterra.legacy.mixin;

import de.madbyte.finisterra.legacy.SeededVisitor;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Hands the world seed to Finisterra's density functions while the router is wired to it, see {@link SeededVisitor}. */
@Mixin(RandomState.class)
abstract class RandomStateMixin {
	@Shadow
	@Final
	PositionalRandomFactory random;

	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseRouter;mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/NoiseRouter;"))
	private DensityFunction.Visitor finisterra$withSeed(DensityFunction.Visitor wiring) {
		return new SeededVisitor(wiring, random);
	}
}

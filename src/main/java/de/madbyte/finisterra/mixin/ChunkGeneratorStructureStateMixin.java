package de.madbyte.finisterra.mixin;

import com.llamalad7.mixinextras.sugar.Local;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.world.WorldBounds;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.StrongholdRings;
import de.madbyte.finisterra.worldgen.structure.GuaranteedPlacement;
import de.madbyte.finisterra.worldgen.structure.MangroveSwampHuts;
import de.madbyte.finisterra.worldgen.structure.MansionFoundation;
import de.madbyte.finisterra.worldgen.structure.RockFormations;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteeAccess;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteeContext;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Leaves out the rock formations where they are off or scales their frequency, lets swamp huts into mangrove swamps, plans the
 * structure guarantee before vanilla derives its placements, and gives concentric ring sets (strongholds) a single start inside
 * the world, see {@link StrongholdRings}.
 */
@Mixin(ChunkGeneratorStructureState.class)
abstract class ChunkGeneratorStructureStateMixin implements StructureGuaranteeAccess {
	@Shadow
	@Final
	private BiomeSource biomeSource;

	@Shadow
	@Final
	@Mutable
	private List<Holder<StructureSet>> possibleStructureSets;

	@Shadow
	@Final
	private long concentricRingsSeed;

	@Unique
	private @Nullable StructureGuaranteeContext finisterra$guaranteeContext;

	// Null until planned: field initializers of mixin fields are not applied.
	@Unique
	private @Nullable Map<ResourceKey<StructureSet>, Holder<StructureSet>> finisterra$replacedSets;

	@Unique
	private @Nullable List<StructureGuaranteePlanner.Outcome> finisterra$outcomes;

	// Before vanilla leaves out the sets without a biome of the world.
	@Inject(method = "createForNormal", at = @At("HEAD"))
	private static void finisterra$allowMangroveSwampHuts(CallbackInfoReturnable<ChunkGeneratorStructureState> cir,
			@Local(argsOnly = true) BiomeSource biomeSource, @Local(argsOnly = true) HolderLookup<StructureSet> structureSets) {
		if (biomeSource instanceof FiniteBiomeSource) {
			MangroveSwampHuts.allow(structureSets, biomeSource);
		}
	}

	@Override
	public void finisterra$guaranteeStructures(StructureGuaranteeContext context) {
		finisterra$guaranteeContext = context;
	}

	@Override
	public List<StructureGuaranteePlanner.Outcome> finisterra$guaranteeOutcomes() {
		List<StructureGuaranteePlanner.Outcome> outcomes = finisterra$outcomes;
		return outcomes != null ? outcomes : List.of();
	}

	// Before vanilla derives the placements per structure and the ring positions from the sets.
	@Inject(method = "generatePositions", at = @At("HEAD"))
	private void finisterra$planGuaranteedStructures(CallbackInfo ci) {
		possibleStructureSets = RockFormations.adjustedSets(possibleStructureSets, biomeSource);
		if (!(biomeSource instanceof FiniteBiomeSource source)) {
			return;
		}
		source.setMansionStructures(MansionFoundation.mansionSetStructures(possibleStructureSets));
		StructureGuaranteeContext context = finisterra$guaranteeContext;
		if (context == null) {
			return;
		}
		StructureGuaranteePlanner.Plan plan = new StructureGuaranteePlanner((ChunkGeneratorStructureState) (Object) this, source, context)
				.plan(possibleStructureSets);
		possibleStructureSets = plan.structureSets();
		finisterra$replacedSets = plan.replacements();
		finisterra$outcomes = plan.outcomes();
		plan.outcomes().forEach(outcome -> Finisterra.LOGGER.info("Structure guarantee for {}: {}, {} vanilla attempts, {} added, {} removed{}",
				outcome.structureSet(), outcome.possible() ? "guaranteed" : "none of its biomes enabled", outcome.vanillaStarts(), outcome.added(),
				outcome.removed(), outcome.possible() && !outcome.satisfied() ? ", no spot found" : ""));
	}

	@Inject(method = "generateRingPositions", at = @At("HEAD"), cancellable = true)
	private void finisterra$replaceRingStarts(Holder<StructureSet> structureSet, ConcentricRingsStructurePlacement placement,
			CallbackInfoReturnable<CompletableFuture<List<ChunkPos>>> cir) {
		if (placement instanceof GuaranteedPlacement guaranteed) {
			cir.setReturnValue(CompletableFuture.completedFuture(guaranteed.starts()));
		} else if (biomeSource instanceof FiniteBiomeSource source && placement.count() > 0) {
			long seed = concentricRingsSeed ^ structureSet.unwrapKey().map(key -> (long) key.identifier().hashCode()).orElse(0L);
			WorldBounds bounds = new WorldBounds(source.settings().worldBlocks());
			cir.setReturnValue(CompletableFuture.completedFuture(List.of(StrongholdRings.singleStart(bounds, seed))));
		}
	}

	// Exclusion zones of other sets point to the registry holder, whose placement does not know the added starts.
	@ModifyVariable(method = "hasStructureChunkInRange", at = @At("HEAD"), argsOnly = true)
	private Holder<StructureSet> finisterra$useReplacedSet(Holder<StructureSet> structureSet) {
		Map<ResourceKey<StructureSet>, Holder<StructureSet>> replacedSets = finisterra$replacedSets;
		if (replacedSets == null || replacedSets.isEmpty()) {
			return structureSet;
		}
		return structureSet.unwrapKey().map(key -> replacedSets.getOrDefault(key, structureSet)).orElse(structureSet);
	}
}

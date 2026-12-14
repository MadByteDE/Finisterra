package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.mixin.StructurePlacementAccessor;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.SeamFilter;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.structure.StructureGuarantee.Candidate;
import de.madbyte.finisterra.worldgen.structure.StructureGuarantee.Spot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

//? if >=26.1
import net.minecraft.world.level.Level;

/**
 * Plans the starts of the guaranteed structure sets of a finite world (see {@link StructureGuarantee}) and replaces the
 * placement of every set that needs added starts with a {@link GuaranteedPlacement}. Sets whose vanilla attempts already
 * generate keep their placement, so they stay exactly vanilla. Details: docs/agents/structures.md.
 */
public final class StructureGuaranteePlanner {
	public static final String ANCIENT_CITIES = "minecraft:ancient_cities";
	public static final TagKey<StructureSet> GUARANTEED = TagKey.create(Registries.STRUCTURE_SET, Finisterra.id("guaranteed"));
	/** Structures that may also generate below the sea, but are meant to be found below the island; starts below the sea do not count. */
	private static final TagKey<StructureSet> GUARANTEED_UNDER_LAND = TagKey.create(Registries.STRUCTURE_SET, Finisterra.id("guaranteed_under_land"));
	/**
	 * Guaranteed structures that the uniform deep ocean around the island would otherwise get at almost every vanilla
	 * attempt (ocean monuments): at most one per {@link #LIMITED_CHUNKS_PER_START} chunks of world size.
	 */
	private static final TagKey<StructureSet> LIMITED_BY_WORLD_SIZE = TagKey.create(Registries.STRUCTURE_SET, Finisterra.id("limited_by_world_size"));
	private static final int MINIMUM_STARTS = 1;
	/** The ocean ring grows with the world size, not with its area, so limited structures grow linearly. */
	private static final int LIMITED_CHUNKS_PER_START = 64;
	/** Each check runs the vanilla generation of the structure, which can take some milliseconds for jigsaw structures. */
	private static final int MAX_CHECKS = 64;
	/** About this many samples per axis, whatever the world size: one per chunk on the smallest worlds, where beaches are thin. */
	private static final int SAMPLES_PER_AXIS = 64;
	private static final int CELL_CORE_TIER = 0;
	private static final int SAMPLE_TIER = 1;
	/** Heights at which samples look for a fitting biome besides the surface: sea level, caves, trial chambers and ancient cities. */
	private static final int[] SAMPLE_HEIGHTS = {63, 0, -32, -52};

	/**
	 * @param vanillaStarts vanilla attempts on the island, whether or not they generate
	 * @param added         starts added to reach the minimum
	 * @param satisfied     whether at least one start is known to generate
	 * @param removed       vanilla attempts dropped to stay within the limit of the world size
	 */
	public record Outcome(String structureSet, boolean possible, int vanillaStarts, int added, boolean satisfied, int removed) {
		/** A set none of whose structures can start in the world, as none of their biomes is enabled. */
		static Outcome impossible(String structureSet) {
			return new Outcome(structureSet, false, 0, 0, false, 0);
		}

		void log() {
			Finisterra.LOGGER.info("Structure guarantee for {}: {}, {} vanilla attempts, {} added, {} removed{}", structureSet,
					possible ? "guaranteed" : "none of its biomes enabled", vanillaStarts, added, removed, possible && !satisfied ? ", no spot found" : "");
		}
	}

	/**
	 * @param structureSets the possible structure sets of the level, with replaced placements where starts were added
	 * @param replacements  replaced sets by their registry key, for lookups that go through the registry holder
	 */
	public record Plan(List<Holder<StructureSet>> structureSets, Map<ResourceKey<StructureSet>, Holder<StructureSet>> replacements,
			List<Outcome> outcomes) {
	}

	private final ChunkGeneratorStructureState state;
	private final FiniteBiomeSource biomeSource;
	private final FiniteWorldSettings settings;
	private final StructureGuaranteeContext context;
	private final Climate.Sampler climateSampler;
	private final VersionCompat.BiomeAt biomes;
	private final Optional<BiomeLayout> layout;
	private final Set<Holder<Biome>> possibleBiomes;
	private final int minChunk;
	private final int maxChunk;
	/** All starts per planned set, so that later sets can keep away from them (exclusion zones). */
	private final Map<ResourceKey<StructureSet>, List<Spot>> plannedStarts = new HashMap<>();
	/** Biomes per column (packed block x and z), shared by all sets; the surface costs a whole noise column. */
	private final Map<Long, List<Holder<Biome>>> columnBiomes = new HashMap<>();
	private final Map<Long, Holder<Biome>> surfaceBiomes = new HashMap<>();
	/** Surface heights of the sample grid, computed in parallel when the first surface is asked for. */
	private Map<Long, Integer> sampleSurfaces;

	public StructureGuaranteePlanner(ChunkGeneratorStructureState state, FiniteBiomeSource biomeSource, StructureGuaranteeContext context) {
		this.state = state;
		this.biomeSource = biomeSource;
		this.settings = biomeSource.settings();
		this.context = context;
		// First: on 26.x, compiling the climate sampler creates the layout.
		this.climateSampler = VersionCompat.cachingClimateSampler(state.randomState());
		this.biomes = VersionCompat.biomes(biomeSource, climateSampler);
		this.layout = biomeSource.layouts().current();
		this.possibleBiomes = biomeSource.possibleBiomes();
		this.minChunk = -settings.worldChunks() / 2;
		this.maxChunk = settings.worldChunks() / 2 - 1;
	}

	public Plan plan(List<Holder<StructureSet>> possibleSets) {
		HolderLookup.RegistryLookup<StructureSet> registry = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
		Set<ResourceKey<StructureSet>> guaranteed = new HashSet<>(keysOf(registry, GUARANTEED));
		guaranteed.removeIf(key -> !settings.guarantees(key.identifier().toString()));
		Set<ResourceKey<StructureSet>> underLand = keysOf(registry, GUARANTEED_UNDER_LAND);
		Set<ResourceKey<StructureSet>> limited = keysOf(registry, LIMITED_BY_WORLD_SIZE);
		List<Holder<StructureSet>> result = new ArrayList<>(possibleSets);
		Map<ResourceKey<StructureSet>, Holder<StructureSet>> replacements = new LinkedHashMap<>();
		List<Outcome> outcomes = new ArrayList<>();
		List<Holder<StructureSet>> planningOrder = inPlanningOrder(possibleSets, guaranteed);
		List<Structure> checked = planningOrder.stream()
				.flatMap(set -> set.value().structures().stream())
				.map(entry -> entry.structure().value())
				.filter(this::canGenerateHere)
				.toList();
		TemplatePreloader.preload(checked, context.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL), context.structureTemplateManager());
		for (Holder<StructureSet> set : planningOrder) {
			ResourceKey<StructureSet> key = set.unwrapKey().orElseThrow();
			String id = key.identifier().toString();
			if (!(set.value().placement() instanceof RandomSpreadStructurePlacement placement)) {
				Finisterra.LOGGER.warn("Cannot guarantee structure set {}: only random spread placements are supported", id);
				continue;
			}
			if (set.value().structures().stream().noneMatch(entry -> canGenerateHere(entry.structure().value()))) {
				outcomes.add(Outcome.impossible(id));
				continue;
			}
			PlannedSet planned = planSet(set.value(), id, placement, underLand.contains(key), limited.contains(key));
			plannedStarts.put(key, planned.starts());
			outcomes.add(planned.outcome());
			if (planned.changesVanilla()) {
				List<ChunkPos> starts = planned.starts().stream().map(spot -> new ChunkPos(spot.chunkX(), spot.chunkZ())).toList();
				GuaranteedPlacement guaranteedPlacement = new GuaranteedPlacement(id, VersionCompat.locateOffset(placement), starts);
				Holder<StructureSet> replacement = Holder.direct(new StructureSet(set.value().structures(), guaranteedPlacement));
				result.set(result.indexOf(set), replacement);
				replacements.put(key, replacement);
			}
		}
		// Vanilla leaves out the sets without a possible biome before they get here.
		Set<ResourceKey<StructureSet>> possibleKeys = new HashSet<>();
		possibleSets.forEach(set -> set.unwrapKey().ifPresent(possibleKeys::add));
		guaranteed.stream().filter(key -> !possibleKeys.contains(key)).forEach(key -> outcomes.add(Outcome.impossible(key.identifier().toString())));
		outcomes.forEach(Outcome::log);
		return new Plan(List.copyOf(result), replacements, outcomes);
	}

	/** The starts of one set: vanilla's, plus added ones until it is satisfied, minus the ones over its limit. */
	private PlannedSet planSet(StructureSet set, String id, RandomSpreadStructurePlacement placement, boolean underLand, boolean limited) {
		List<Spot> vanillaStarts = vanillaStarts(placement);
		Set<Holder<Biome>> setBiomes = biomesOf(set);
		Predicate<Spot> counts = underLand ? this::isUnderLand : spot -> true;
		// Both checks are expensive and asked again by the fallback and the limit, so their results are kept per set.
		Map<Spot, Boolean> fitsBiome = new HashMap<>();
		Map<Spot, Boolean> generated = new HashMap<>();
		Predicate<Spot> mightGenerate = spot -> counts.test(spot) && fitsBiome.computeIfAbsent(spot, s -> hasBiomeInColumn(s, setBiomes));
		Predicate<Spot> generates = spot -> counts.test(spot) && generated.computeIfAbsent(spot, s -> generates(set, s));
		Random random = new Random(state.getLevelSeed() ^ id.hashCode());
		StructureGuarantee.Request request = request(set, placement, vanillaStarts);
		StructureGuarantee.Result planned = StructureGuarantee.plan(request, mightGenerate, generates, random);
		// Fallback: a mansion on unsuitable ground rather than none.
		if (!planned.satisfied() && MansionFoundation.containsMansion(set)) {
			biomeSource.allowSteepMansions();
			generated.clear();
			planned = StructureGuarantee.plan(request, mightGenerate, generates, random);
		}
		List<Spot> kept = limited
				? StructureGuarantee.limit(planned.starts(), limitFor(settings), mightGenerate, generates, MAX_CHECKS, random)
				: planned.starts();
		int removed = planned.starts().size() - kept.size();
		Outcome outcome = new Outcome(id, true, vanillaStarts.size(), planned.added(), planned.satisfied(), removed);
		return new PlannedSet(kept, outcome);
	}

	private record PlannedSet(List<Spot> starts, Outcome outcome) {
		boolean changesVanilla() {
			return outcome.added() > 0 || outcome.removed() > 0;
		}
	}

	private static int limitFor(FiniteWorldSettings settings) {
		return Math.max(MINIMUM_STARTS, settings.worldChunks() / LIMITED_CHUNKS_PER_START);
	}

	private StructureGuarantee.Request request(StructureSet set, RandomSpreadStructurePlacement placement, List<Spot> vanillaStarts) {
		List<Spot> exclusions = List.of();
		int exclusionRange = 0;
		Optional<AbstractSpreadingStructurePlacement.ExclusionZone> exclusionZone =
				((StructurePlacementAccessor) placement).finisterra$exclusionZone();
		if (exclusionZone.isPresent()) {
			exclusions = startsOf(exclusionZone.get().otherSet());
			exclusionRange = exclusionZone.get().chunkCount();
		}
		List<Candidate> candidates = new ArrayList<>();
		Set<String> biomeIds = biomesOf(set).stream()
				.flatMap(biome -> biome.unwrapKey().stream())
				.map(biomeKey -> biomeKey.identifier().toString())
				.collect(Collectors.toSet());
		layout.ifPresent(cells -> {
			StructureGuarantee.cellCores(cells.placements(), biomeIds, CELL_CORE_TIER).stream()
					.filter(candidate -> isOnTheIsland(candidate.spot()))
					.forEach(candidates::add);
			// Cave spots, for ancient cities in a deep dark spot; the samples can miss them on large islands.
			cells.caveSpots().spots().stream()
					.filter(spot -> biomeIds.contains(spot.target().biome()))
					.map(spot -> new Candidate(Spot.ofBlock(spot.x(), spot.z()), CELL_CORE_TIER))
					.filter(candidate -> isOnTheIsland(candidate.spot()))
					.forEach(candidates::add);
		});
		candidates.addAll(samples());
		return new StructureGuarantee.Request(vanillaStarts, candidates, MINIMUM_STARTS, placement.separation(), exclusions, exclusionRange,
				MAX_CHECKS);
	}

	/**
	 * Every chunk where vanilla attempts the set within the world, outside the seam. Vanilla's exclusion zones are left to
	 * {@link StructureGuarantee}, since checking them here would ask the structure state for positions being planned.
	 */
	private List<Spot> vanillaStarts(RandomSpreadStructurePlacement placement) {
		long seed = state.getLevelSeed();
		int spacing = placement.spacing();
		List<Spot> starts = new ArrayList<>();
		for (int cellX = Math.floorDiv(minChunk, spacing); cellX <= Math.floorDiv(maxChunk, spacing); cellX++) {
			for (int cellZ = Math.floorDiv(minChunk, spacing); cellZ <= Math.floorDiv(maxChunk, spacing); cellZ++) {
				ChunkPos chunk = placement.getPotentialStructureChunk(seed, cellX * spacing, cellZ * spacing);
				Spot spot = new Spot(VersionCompat.chunkX(chunk), VersionCompat.chunkZ(chunk));
				if (isOnTheIsland(spot) && placement.applyAdditionalChunkRestrictions(spot.chunkX(), spot.chunkZ(), seed)) {
					starts.add(spot);
				}
			}
		}
		return starts;
	}

	/** Planned starts of a guaranteed set, otherwise the vanilla attempts of the set. */
	private List<Spot> startsOf(Holder<StructureSet> set) {
		Optional<ResourceKey<StructureSet>> key = set.unwrapKey();
		if (key.isPresent() && plannedStarts.containsKey(key.get())) {
			return plannedStarts.get(key.get());
		}
		return set.value().placement() instanceof RandomSpreadStructurePlacement placement ? vanillaStarts(placement) : List.of();
	}

	/** A grid of spots over the world; the biome filter in {@link StructureGuarantee#plan} sorts out most of them. */
	private List<Candidate> samples() {
		int spacing = Math.max(1, settings.worldChunks() / SAMPLES_PER_AXIS);
		List<Candidate> samples = new ArrayList<>();
		for (int chunkX = minChunk; chunkX <= maxChunk; chunkX += spacing) {
			for (int chunkZ = minChunk; chunkZ <= maxChunk; chunkZ += spacing) {
				Spot spot = new Spot(chunkX, chunkZ);
				if (isOnTheIsland(spot)) {
					samples.add(new Candidate(spot, SAMPLE_TIER));
				}
			}
		}
		return samples;
	}

	private static Set<Holder<Biome>> biomesOf(StructureSet set) {
		return set.structures().stream().flatMap(entry -> entry.structure().value().biomes().stream()).collect(Collectors.toSet());
	}

	/**
	 * Whether one of the biomes occurs where structures of the chunk check it (chunk center, or near the corner for jigsaw
	 * structures): a quick filter that can miss starts near biome borders.
	 */
	private boolean hasBiomeInColumn(Spot spot, Set<Holder<Biome>> wanted) {
		return hasBiomeInColumn(spot.centerX(), spot.centerZ(), wanted) || hasBiomeInColumn(spot.cornerX(), spot.cornerZ(), wanted);
	}

	/** Structures may start below the surface, so a few heights are sampled besides the surface. */
	private boolean hasBiomeInColumn(int blockX, int blockZ, Set<Holder<Biome>> wanted) {
		long column = VersionCompat.pack(blockX, blockZ);
		if (columnBiomes.computeIfAbsent(column, key -> biomesBelowSurface(blockX, blockZ)).stream().anyMatch(wanted::contains)) {
			return true;
		}
		// Surface structures on hills start well above sea level, where the biome can differ from the one below.
		return wanted.contains(surfaceBiomes.computeIfAbsent(column, key -> surfaceBiome(blockX, blockZ)));
	}

	private List<Holder<Biome>> biomesBelowSurface(int blockX, int blockZ) {
		List<Holder<Biome>> found = new ArrayList<>(SAMPLE_HEIGHTS.length);
		for (int height : SAMPLE_HEIGHTS) {
			found.add(biomeAt(blockX, height, blockZ));
		}
		return found;
	}

	private Holder<Biome> surfaceBiome(int blockX, int blockZ) {
		Integer sampled = sampleSurfaces().get(VersionCompat.pack(blockX, blockZ));
		int surface = sampled != null ? sampled : surfaceHeight(blockX, blockZ);
		return biomeAt(blockX, surface, blockZ);
	}

	/** Both columns of every sample that {@link #hasBiomeInColumn(Spot, Set)} reads; a set without a fitting biome reads them all. */
	private Map<Long, Integer> sampleSurfaces() {
		if (sampleSurfaces == null) {
			List<int[]> columns = samples().stream()
					.map(Candidate::spot)
					.flatMap(spot -> Stream.of(new int[] {spot.centerX(), spot.centerZ()}, new int[] {spot.cornerX(), spot.cornerZ()}))
					.toList();
			List<Integer> heights = Parallel.map(columns, column -> surfaceHeight(column[0], column[1]));
			sampleSurfaces = new HashMap<>();
			for (int i = 0; i < columns.size(); i++) {
				sampleSurfaces.put(VersionCompat.pack(columns.get(i)[0], columns.get(i)[1]), heights.get(i));
			}
		}
		return sampleSurfaces;
	}

	private int surfaceHeight(int blockX, int blockZ) {
		return VersionCompat.surfaceHeight(context.chunkGenerator(), blockX, blockZ, context.heightAccessor(), state.randomState());
	}

	private Holder<Biome> biomeAt(int blockX, int blockY, int blockZ) {
		return biomes.at(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockY), QuartPos.fromBlock(blockZ));
	}

	/**
	 * Runs the vanilla generation of the set's structures at the spot, the same as when the chunk is generated. Vanilla
	 * tries every structure of a set until one generates, so one is enough.
	 */
	private boolean generates(StructureSet set, Spot spot) {
		ChunkPos chunk = new ChunkPos(spot.chunkX(), spot.chunkZ());
		RandomState randomState = state.randomState();
		for (StructureSet.StructureSelectionEntry entry : set.structures()) {
			Structure structure = entry.structure().value();
			if (!canGenerateHere(structure)) {
				continue;
			}
			try {
				//? if >26.3 {
				StructureStart start = structure.generate(entry.structure(), Level.OVERWORLD, context.registryAccess(), context.chunkGenerator(),
						biomeSource, climateSampler, randomState, context.structureTemplateManager(), state.getLevelSeed(), chunk, context.heightAccessor(),
						structure.biomes()::contains);
				boolean valid = start != null && !isPlaceholder(start);
				//?} else if >=26.1 {
				/*StructureStart start = structure.generate(entry.structure(), Level.OVERWORLD, context.registryAccess(), context.chunkGenerator(),
						biomeSource, climateSampler, randomState, context.structureTemplateManager(), state.getLevelSeed(), chunk, 0,
						context.heightAccessor(), structure.biomes()::contains);
				boolean valid = start.isValid() && !isPlaceholder(start);
				*///?} else {
				/*StructureStart start = structure.generate(context.registryAccess(), context.chunkGenerator(), biomeSource, randomState,
						context.structureTemplateManager(), state.getLevelSeed(), chunk, 0, context.heightAccessor(), structure.biomes()::contains);
				boolean valid = start.isValid() && !isPlaceholder(start);
				*///?}
				if (valid) {
					return true;
				}
			} catch (RuntimeException e) {
				Finisterra.LOGGER.warn("Checking structure {} at chunk {} failed", entry.structure().getRegisteredName(), chunk, e);
			}
		}
		return false;
	}

	/**
	 * A single jigsaw block: how data packs remove a structure (an empty jigsaw piece in its place), which then exists
	 * without any building. Other structures can be that small (buried treasure).
	 */
	private static boolean isPlaceholder(StructureStart start) {
		BoundingBox box = start.getBoundingBox();
		return box.getXSpan() <= 1 && box.getYSpan() <= 1 && box.getZSpan() <= 1
				&& start.getPieces().stream().allMatch(piece -> piece instanceof PoolElementStructurePiece);
	}

	private boolean canGenerateHere(Structure structure) {
		return structure.biomes().stream().anyMatch(possibleBiomes::contains);
	}

	/** On the land side of the shoreline; bays can still reach in there. Without a layout every spot counts. */
	private boolean isUnderLand(Spot spot) {
		return layout.map(cells -> cells.shape().shoreSeaShare(spot.centerX(), spot.centerZ()) <= 0.0).orElse(true);
	}

	private boolean isOnTheIsland(Spot spot) {
		return spot.chunkX() >= minChunk && spot.chunkX() <= maxChunk && spot.chunkZ() >= minChunk && spot.chunkZ() <= maxChunk
				&& SeamFilter.allowsStructureStart(settings, spot.centerX(), spot.centerZ());
	}

	/** Guaranteed sets in the order of the possible sets, except that sets others keep away from come first (villages before outposts). */
	private static List<Holder<StructureSet>> inPlanningOrder(List<Holder<StructureSet>> possibleSets, Set<ResourceKey<StructureSet>> guaranteed) {
		List<Holder<StructureSet>> sets = possibleSets.stream().filter(set -> set.unwrapKey().filter(guaranteed::contains).isPresent()).toList();
		Set<ResourceKey<StructureSet>> excluded = new HashSet<>();
		for (Holder<StructureSet> set : sets) {
			if (set.value().placement() instanceof AbstractSpreadingStructurePlacement placement) {
				((StructurePlacementAccessor) placement).finisterra$exclusionZone()
						.flatMap(zone -> zone.otherSet().unwrapKey())
						.ifPresent(excluded::add);
			}
		}
		return sets.stream().sorted(Comparator.comparing((Holder<StructureSet> set) -> !excluded.contains(set.unwrapKey().orElseThrow()))).toList();
	}

	private static Set<ResourceKey<StructureSet>> keysOf(HolderLookup.RegistryLookup<StructureSet> registry, TagKey<StructureSet> tag) {
		return registry.get(tag).stream().flatMap(HolderSet::stream).flatMap(set -> set.unwrapKey().stream()).collect(Collectors.toSet());
	}
}

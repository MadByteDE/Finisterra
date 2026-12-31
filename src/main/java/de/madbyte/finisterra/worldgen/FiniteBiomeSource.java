package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.datafixers.util.Pair;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.compat.BiomeMods;
import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeClimateGroup;
import de.madbyte.finisterra.config.BiomeKind;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.ModBiomeClimate;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.BiomeLookup;
import de.madbyte.finisterra.worldgen.biome.BiomeTarget;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.CaveTarget;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.biome.TargetBox;
import de.madbyte.finisterra.worldgen.biome.WindsweptBiomes;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.structure.MansionFoundation;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
//? if >26.3
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.minecraft.world.level.levelgen.structure.Structure;

import org.jspecify.annotations.Nullable;

//? if >=26.1 {
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
//?}

/**
 * Overworld biome source of a finite world. It carries the {@link FiniteWorldSettings}, which makes them part of the
 * saved world, and the world's layout, which the terrain shares; biomes come from vanilla's multi-noise parameter list
 * with the climate the layout gives.
 */
public final class FiniteBiomeSource extends BiomeSource {
	public static final Identifier ID = Finisterra.id("finite_island");
	public static final MapCodec<FiniteBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			// Every biome gets an explicit rule, so saved worlds never depend on default rules; biomes added later keep none.
			SettingsCodecs.fieldWithDefault(FiniteWorldSettings.CODEC, "settings", FiniteWorldSettings.DEFAULT)
					.forGetter(source -> source.settings.withExplicitRules(source.biomeIdsWithRules())),
			MultiNoiseBiomeSourceParameterList.CODEC.fieldOf("parameters").forGetter(source -> source.parameters),
			// Fixed on creation, so that biome mods installed later leave the world as it is; missing means all loaded ones.
			Codec.STRING.listOf().optionalFieldOf("biome_regions").forGetter(source -> Optional.of(source.biomeRegionIds())),
			// Fixed on creation like the regions; missing means vanilla's for a saved world, see WindsweptBiomes.
			Codec.STRING.listOf().optionalFieldOf("windswept_biomes").forGetter(source -> Optional.of(source.windsweptBiomes.get())),
			RegistryOps.retrieveGetter(Registries.BIOME)
	).apply(instance, instance.stable(FiniteBiomeSource::new)));

	/** Plain and frozen or snowy variant, for single-biome islands. */
	private static final List<String> RIVERS = List.of("minecraft:river", "minecraft:frozen_river");
	private static final List<String> BEACHES = List.of("minecraft:beach", "minecraft:snowy_beach");
	/** Convention tag of Fabric and NeoForge for biomes with snow on the ground. */
	private static final TagKey<Biome> IS_SNOWY = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", "is_snowy"));
	/** From this {@code worldgen_version} on, the oceans of biome mods get patches of the sea. */
	private static final int MOD_OCEANS_SINCE_WORLDGEN_VERSION = 5;
	private static final String DOWNFALL = "downfall";
	/** Counts as humid and as dry, see {@link ModBiomeClimate}. */
	private static final float UNKNOWN_DOWNFALL = 0.3F;

	private final FiniteWorldSettings settings;
	private final Holder<MultiNoiseBiomeSourceParameterList> parameters;
	/** The biome regions the world was created with, empty for a world about to be created. */
	private final Optional<List<String>> storedRegions;
	private final HolderGetter<Biome> biomes;
	/** Where a region of a biome mod leaves the choice to vanilla. */
	private final Set<String> placeholders = BiomeMods.placeholders();
	private final Set<ResourceKey<Biome>> placeholderKeys = placeholders.stream()
			.map(id -> ResourceKey.create(Registries.BIOME, Identifier.parse(id)))
			.collect(Collectors.toSet());
	// Lazy: the parameter list may not be bound yet while the world preset is decoded.
	private final Supplier<Regions> regions;
	// Separate from the regions: with a single biome it reads biome tags, which are bound later.
	private final Supplier<InWorld> inWorld;
	/** By the biomes an island leaves out; one entry per world in practice. */
	private final Map<Set<String>, IslandParameters> islandParameters = new ConcurrentHashMap<>();
	/** Whether windswept biomes hand their climate to others outside their cells, see {@link WindsweptBiomes}. */
	private final boolean windsweptInCellsOnly;
	private final Optional<List<String>> storedWindswept;
	private final Supplier<List<String>> windsweptBiomes;
	private final Supplier<List<ResourceKey<Biome>>> windsweptKeys;
	private final Supplier<List<Climate.ParameterList<Holder<Biome>>>> enabledOutsideWindswept;
	private final Supplier<ModOceans> modOceans;
	private final LayoutProvider layouts;
	/** Set by the structure guarantee when no mansion fits on flat ground, see {@link MansionFoundation}. */
	private volatile boolean steepMansionsAllowed;
	/** The structures of sets with a woodland mansion, see {@link MansionFoundation#mansionSetStructures}. */
	private volatile Set<Structure> mansionStructures = Set.of();

	public FiniteBiomeSource(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters,
			Optional<List<String>> storedRegions, Optional<List<String>> storedWindswept, HolderGetter<Biome> biomes) {
		this.settings = settings;
		this.parameters = parameters;
		this.storedRegions = storedRegions.map(List::copyOf);
		this.biomes = biomes;
		this.regions = Suppliers.memoize(this::collectRegions);
		this.inWorld = Suppliers.memoize(this::collectInWorld);
		this.windsweptInCellsOnly = settings.worldgenVersion() >= WindsweptBiomes.SINCE_WORLDGEN_VERSION;
		this.storedWindswept = storedWindswept.map(List::copyOf);
		Optional<List<String>> savedWindswept = this.storedWindswept.or(() -> storedRegions.map(stored -> List.copyOf(WindsweptBiomes.VANILLA)));
		this.windsweptBiomes = Suppliers.memoize(() -> savedWindswept
				.orElseGet(() -> BiomeParameters.windsweptBiomes(regions.get().byRegion(), FiniteBiomeSource::idOf)));
		this.windsweptKeys = Suppliers.memoize(() -> windsweptBiomes.get().stream()
				.map(id -> ResourceKey.create(Registries.BIOME, Identifier.parse(id)))
				.toList());
		this.enabledOutsideWindswept = Suppliers.memoize(() -> windsweptInCellsOnly ? enabledWithout(windsweptBiomes.get())
				: regions.get().enabled());
		this.modOceans = Suppliers.memoize(this::collectModOceans);
		// Natural deep dark is often scattered or too deep for the start of an ancient city, so a guarantee gets a spot.
		BiomeLayout.Config config = new BiomeLayout.Config(settings.biomeCellChunks() * 16, settings.climateLayout(), settings.seaClimate(),
				settings.mountains(), settings.inlandWater(), settings.biomeVariety(), settings.guarantees(StructureGuaranteePlanner.ANCIENT_CITIES),
				settings.worldgenVersion());
		this.layouts = new LayoutProvider(IslandGeometry.of(settings), config, this::cellTargets, this::caveTargets, new BiomeLookup() {
			@Override
			public String biomeAt(int region, float[] climate, float depth) {
				return FiniteBiomeSource.this.biomeAt(region, climate, depth);
			}

			@Override
			public String biomeOutsideWindswept(int region, float[] climate) {
				return idOf(find(enabledOutsideWindswept.get(), region, climate, 0.0F));
			}
		});
	}

	/** The biome source of the server's overworld, if it is a finite world. */
	public static Optional<FiniteBiomeSource> of(MinecraftServer server) {
		return server.overworld().getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource source
				? Optional.of(source)
				: Optional.empty();
	}

	public static Optional<FiniteWorldSettings> settingsOf(ChunkGenerator generator) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source.settings) : Optional.empty();
	}

	public FiniteWorldSettings settings() {
		return settings;
	}

	/** The same biomes with other settings, for a world about to be created. */
	public FiniteBiomeSource withSettings(FiniteWorldSettings newSettings) {
		return new FiniteBiomeSource(newSettings, parameters, storedRegions, storedWindswept, biomes);
	}

	/** For a world created anew from a saved one ("Re-Create"): the biome mods installed now, as in any new world. */
	public Optional<FiniteBiomeSource> withInstalledBiomeMods() {
		if (storedRegions.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(new FiniteBiomeSource(settings, parameters, Optional.empty(), Optional.empty(), biomes));
	}

	public LayoutProvider layouts() {
		return layouts;
	}

	/**
	 * The world's biomes by region, without their tags.
	 *
	 * @param available   the regions of the loaded biome mods, whether the world uses them or not
	 * @param used        the regions the world uses, in the order of their index after vanilla's 0
	 * @param byRegion    the parameter lists by region index: vanilla's first, then those of the used regions
	 * @param settings    the settings the biomes follow, see {@link #withLandBiome}
	 * @param added       biomes that came after the world was created (new vanilla biomes, mods installed later), without a stored
	 *                    rule: they occur only where vanilla's climate places them, without cells or cave spots, so the world keeps
	 *                    its layout; none in a world about to be created
	 * @param lazyIsland  the lists with the cave biomes shifted against the land bias
	 * @param lazyEnabled the island's lists without the disabled biomes
	 */
	private record Regions(List<BiomeRegion> available, List<BiomeRegion> used, List<Climate.ParameterList<Holder<Biome>>> byRegion,
			FiniteWorldSettings settings, Set<String> added, Supplier<List<Climate.ParameterList<Holder<Biome>>>> lazyIsland,
			Supplier<List<Climate.ParameterList<Holder<Biome>>>> lazyEnabled) {
		// Built on first use: every new list builds vanilla's search tree, and the settings screen needs neither.
		List<Climate.ParameterList<Holder<Biome>>> island() {
			return lazyIsland.get();
		}

		List<Climate.ParameterList<Holder<Biome>>> enabled() {
			return lazyEnabled.get();
		}
	}

	private Regions collectRegions() {
		List<BiomeRegion> available = BiomeMods.regions(biomes, parameters.value().parameters(), settings.worldgenVersion());
		// The stored regions in their order, as far as their mods are loaded; all loaded ones for a new world.
		List<BiomeRegion> used = storedRegions.map(ids -> ids.stream()
				.flatMap(id -> available.stream().filter(region -> region.id().equals(id)).findFirst().stream())
				.toList()).orElse(available);
		List<Climate.ParameterList<Holder<Biome>>> byRegion = new ArrayList<>();
		byRegion.add(parameters.value().parameters());
		used.forEach(region -> byRegion.add(region.parameters()));
		FiniteWorldSettings biomeSettings = withLandBiome(byRegion);
		Set<String> added = storedRegions.isEmpty() ? Set.of() : biomeIds(byRegion).stream()
				.filter(biome -> !settings.biomeRules().containsKey(biome))
				.collect(Collectors.toUnmodifiableSet());
		List<Climate.ParameterList<Holder<Biome>>> lists = List.copyOf(byRegion);
		Supplier<List<Climate.ParameterList<Holder<Biome>>>> island = Suppliers.memoize(() -> BiomeParameters.withCaveContinentalnessShift(lists,
				FiniteBiomeSource::idOf, FiniteNoiseSettings.CAVE_CONTINENTALNESS_SHIFT));
		Supplier<List<Climate.ParameterList<Holder<Biome>>>> enabled = Suppliers.memoize(() -> BiomeParameters.withoutDisabledBiomes(island.get(),
				FiniteBiomeSource::idOf, biomeSettings, noSubstitutes()));
		return new Regions(available, used, lists, biomeSettings, added, island, enabled);
	}

	/**
	 * What the world uses after a single biome takes over the land.
	 *
	 * @param singleBiome     the single biome of the settings, if it is a land biome with cells
	 * @param handover        what the biomes of the layout become, see {@link #singleBiomeHandover}; empty without a single biome
	 * @param worldParameters the enabled lists after the handover; the layout keeps the former
	 */
	private record InWorld(Optional<Holder<Biome>> singleBiome, Map<String, Holder<Biome>> handover,
			List<Climate.ParameterList<Holder<Biome>>> worldParameters) {
	}

	private InWorld collectInWorld() {
		Optional<Holder<Biome>> single = resolveSingleBiome();
		Map<String, Holder<Biome>> handover = single.map(this::singleBiomeHandover).orElse(Map.of());
		return new InWorld(single, handover, withHandover(regions.get().enabled(), handover));
	}

	/**
	 * The oceans that mods bring in regions of their own, which cells alone would hardly ever take into the sea.
	 *
	 * @param regions vanilla's region and those with such oceans
	 */
	private record ModOceans(Set<Holder<Biome>> biomes, List<Integer> regions) {
	}

	/** Reads biome tags, which are bound once a layout exists. */
	private ModOceans collectModOceans() {
		if (settings.worldgenVersion() < MOD_OCEANS_SINCE_WORLDGEN_VERSION) {
			return new ModOceans(Set.of(), List.of());
		}
		List<Climate.ParameterList<Holder<Biome>>> byRegion = regions.get().byRegion();
		Set<Holder<Biome>> oceans = BiomeParameters.entries(byRegion).map(Pair::getSecond).filter(biome -> biome.is(BiomeTags.IS_OCEAN))
				.collect(Collectors.toSet());
		byRegion.get(TargetBox.VANILLA_REGION).values().forEach(entry -> oceans.remove(entry.getSecond()));
		List<Integer> withOceans = new ArrayList<>(List.of(TargetBox.VANILLA_REGION));
		for (int region = 1; region < byRegion.size(); region++) {
			if (byRegion.get(region).values().stream().anyMatch(entry -> oceans.contains(entry.getSecond()))) {
				withOceans.add(region);
			}
		}
		return new ModOceans(oceans, withOceans);
	}

	/** The biome regions of mods that the world uses, by region index. */
	public List<String> biomeRegionIds() {
		return regions.get().used().stream().map(BiomeRegion::id).toList();
	}

	/** The biomes of the regions of mods that the world uses, placeholders left out. */
	public List<String> modRegionBiomeIds() {
		return biomeIds(regions.get().used().stream().map(BiomeRegion::parameters).toList());
	}

	/** Regions the world was created with whose mod is missing now; new chunks then do not match the existing ones. */
	public List<String> missingBiomeRegions() {
		Set<String> available = regions.get().available().stream().map(BiomeRegion::id).collect(Collectors.toSet());
		return storedRegions.orElse(List.of()).stream().filter(region -> !available.contains(region)).toList();
	}

	/** All biomes of all regions, disabled ones included. */
	public List<String> biomeIds() {
		return biomeIds(regions.get().byRegion());
	}

	private List<String> biomeIds(List<Climate.ParameterList<Holder<Biome>>> byRegion) {
		return BiomeParameters.entries(byRegion).map(entry -> idOf(entry.getSecond()))
				.filter(biome -> !placeholders.contains(biome)).distinct().toList();
	}

	private List<String> biomeIdsWithRules() {
		Set<String> added = regions.get().added();
		return biomeIds().stream().filter(biome -> !added.contains(biome)).toList();
	}

	private Set<String> noSubstitutes() {
		Set<String> excluded = new HashSet<>(BiomeParameters.LINEAR_BIOMES);
		excluded.addAll(placeholders);
		return excluded;
	}

	public Optional<Holder<Biome>> singleBiome() {
		return inWorld.get().singleBiome();
	}

	/** Whether the settings name a single biome that is no land biome with cells, so that the island keeps its biomes. */
	public boolean singleBiomeIgnored() {
		return !settings.singleBiome().isEmpty() && singleBiome().isEmpty();
	}

	/** The biome a biome of the layout becomes in the world: the single biome for land biomes with cells. */
	public String biomeInWorld(String layoutBiome) {
		Holder<Biome> biome = inWorld.get().handover().get(layoutBiome);
		return biome != null ? idOf(biome) : layoutBiome;
	}

	/**
	 * Every land biome with cells goes to the single biome; vanilla's rivers and beaches all become the frozen or snowy one
	 * if it snows in the single biome, otherwise the plain one, if that is enabled. Oceans keep their temperatures.
	 */
	private Map<String, Holder<Biome>> singleBiomeHandover(Holder<Biome> single) {
		Map<String, Holder<Biome>> handedOver = new HashMap<>();
		cellBiomes().forEach(biome -> handedOver.put(biome, single));
		boolean snowy = single.value().getBaseTemperature() < BiomeClimateGroup.SNOW_BELOW;
		for (List<String> pair : List.of(RIVERS, BEACHES)) {
			String target = pair.get(snowy ? 1 : 0);
			if (regions.get().settings().ruleFor(target).enabled()) {
				holderOf(target).ifPresent(holder -> pair.forEach(biome -> handedOver.put(biome, holder)));
			}
		}
		return handedOver;
	}

	private Optional<Holder<Biome>> holderOf(String id) {
		return BiomeParameters.entries(regions.get().byRegion()).map(Pair::getSecond).filter(holder -> idOf(holder).equals(id)).findFirst();
	}

	private Optional<Holder<Biome>> resolveSingleBiome() {
		String id = settings.singleBiome();
		if (id.isEmpty()) {
			return Optional.empty();
		}
		Optional<Holder<Biome>> biome = cellBiomes().contains(id) ? holderOf(id) : Optional.empty();
		if (biome.isEmpty()) {
			Finisterra.LOGGER.warn("Single biome {} is no land biome with cells of its own; the island keeps all its biomes", id);
		}
		return biome;
	}

	private Set<String> cellBiomes() {
		return BiomeParameters.cellBiomes(regions.get().island(), FiniteBiomeSource::idOf, withoutCells());
	}

	/** Whether no land biome is enabled, so that the world uses every biome. */
	public boolean usesAllBiomes() {
		return regions.get().settings() != settings;
	}

	/** If no land biome is enabled, the world uses every biome instead of an island without land biomes. */
	private FiniteWorldSettings withLandBiome(List<Climate.ParameterList<Holder<Biome>>> byRegion) {
		if (BiomeParameters.hasEnabledLandBiome(byRegion, FiniteBiomeSource::idOf, settings, noSubstitutes())) {
			return settings;
		}
		Finisterra.LOGGER.warn("No land biome is enabled; the world uses all biomes");
		return settings.withAllBiomesEnabled();
	}

	private static List<Climate.ParameterList<Holder<Biome>>> withHandover(List<Climate.ParameterList<Holder<Biome>>> lists,
			Map<String, Holder<Biome>> handover) {
		return handover.isEmpty() ? lists : BiomeParameters.withBiomesHandedTo(lists, FiniteBiomeSource::idOf, handover);
	}

	/**
	 * The world's lists for an island: the biomes it leaves out hand their climate to others, like disabled ones.
	 *
	 * @param outsideWindswept also without the windswept biomes, for outside their cells
	 */
	private record IslandParameters(List<Climate.ParameterList<Holder<Biome>>> all, List<Climate.ParameterList<Holder<Biome>>> outsideWindswept) {
	}

	private IslandParameters islandParameters(Set<String> leftOut) {
		List<Climate.ParameterList<Holder<Biome>>> all = leftOut.isEmpty() ? inWorld.get().worldParameters() : worldParametersWithout(leftOut);
		if (!windsweptInCellsOnly) {
			return new IslandParameters(all, all);
		}
		Set<String> withoutWindswept = new HashSet<>(leftOut);
		withoutWindswept.addAll(windsweptBiomes.get());
		return new IslandParameters(all, worldParametersWithout(withoutWindswept));
	}

	private List<Climate.ParameterList<Holder<Biome>>> worldParametersWithout(Set<String> biomes) {
		return withHandover(enabledWithout(biomes), inWorld.get().handover());
	}

	/** The enabled biomes without some; all of them if no land would be left, as the sea would take over the island. */
	private List<Climate.ParameterList<Holder<Biome>>> enabledWithout(Collection<String> biomes) {
		Regions current = regions.get();
		FiniteWorldSettings without = current.settings().withBiomesDisabled(biomes);
		if (settings.worldgenVersion() >= BiomeParameters.SEA_AND_LAND_APART_SINCE_WORLDGEN_VERSION
				&& !BiomeParameters.hasEnabledLandBiome(current.byRegion(), FiniteBiomeSource::idOf, without, noSubstitutes())) {
			return current.enabled();
		}
		return BiomeParameters.withoutDisabledBiomes(current.island(), FiniteBiomeSource::idOf, without, noSubstitutes());
	}

	/** Read when the layout is created, when the biome tags are bound. */
	private List<BiomeTarget> cellTargets() {
		Set<String> without = withoutCells();
		without.addAll(regions.get().added());
		return BiomeParameters.cellTargets(regions.get().island(), FiniteBiomeSource::idOf, regions.get().settings(), without,
				Set.copyOf(windsweptBiomes.get()));
	}

	private Set<String> linearBiomes() {
		Set<String> linear = new HashSet<>(BiomeParameters.LINEAR_BIOMES);
		BiomeParameters.entries(regions.get().byRegion())
				.map(Pair::getSecond)
				.filter(biome -> biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER))
				.forEach(biome -> linear.add(idOf(biome)));
		return linear;
	}

	/** Placeholders included, which never become targets. */
	private Set<String> withoutCells() {
		// The cave shift moves no surface entry across the coast, so the unshifted lists give the same set.
		Set<String> without = BiomeParameters.withoutCells(regions.get().byRegion(), FiniteBiomeSource::idOf, linearBiomes());
		without.addAll(placeholders);
		return without;
	}

	/** For the settings screen; caves have no entry at the surface, oceans are tagged as such. */
	public BiomeCatalog biomeCatalog() {
		Set<String> linear = linearBiomes();
		Map<String, BiomeKind> kinds = new HashMap<>();
		Set<String> atSurface = new HashSet<>();
		for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : BiomeParameters.entries(regions.get().byRegion()).toList()) {
			String biome = idOf(entry.getSecond());
			if (BiomeParameters.isAtSurface(entry.getFirst())) {
				atSurface.add(biome);
			}
			BiomeKind kind = linear.contains(biome) ? BiomeKind.LINEAR : entry.getSecond().is(BiomeTags.IS_OCEAN) ? BiomeKind.OCEAN : BiomeKind.SURFACE;
			kinds.put(biome, kind);
		}
		kinds.replaceAll((biome, kind) -> atSurface.contains(biome) ? kind : BiomeKind.CAVE);
		placeholders.forEach(kinds::remove);
		return new BiomeCatalog(biomeIds(), kinds, withoutCells(), modBiomeClimates());
	}

	/**
	 * The own climate of the mod biomes at the surface, for grouping them and for the profiles; linear biomes, placeholders
	 * and oceans have none. Mods also put their biomes into vanilla's list, so every region counts.
	 */
	public Map<String, ModBiomeClimate> modBiomeClimates() {
		Set<String> neutral = new HashSet<>(linearBiomes());
		neutral.addAll(placeholders);
		Map<String, ModBiomeClimate> climates = new HashMap<>();
		BiomeParameters.entries(regions.get().byRegion()).filter(entry -> BiomeParameters.isAtSurface(entry.getFirst())).forEach(entry -> {
			String biome = idOf(entry.getSecond());
			if (!BiomeClimateGroup.isVanilla(biome) && !neutral.contains(biome) && !entry.getSecond().is(BiomeTags.IS_OCEAN)) {
				Biome value = entry.getSecond().value();
				climates.computeIfAbsent(biome, id -> new ModBiomeClimate(value.getBaseTemperature(), downfallOf(value), entry.getSecond().is(IS_SNOWY)));
			}
		});
		return climates;
	}

	/** Biomes keep their downfall private; their network codec writes it next to the temperature. */
	private static float downfallOf(Biome biome) {
		return Biome.NETWORK_CODEC.encodeStart(JsonOps.INSTANCE, biome).result()
				.filter(JsonElement::isJsonObject)
				.map(json -> json.getAsJsonObject().get(DOWNFALL))
				.filter(JsonElement::isJsonPrimitive)
				.map(JsonElement::getAsFloat)
				.orElse(UNKNOWN_DOWNFALL);
	}

	private List<CaveTarget> caveTargets() {
		Set<String> excluded = new HashSet<>(placeholders);
		excluded.addAll(regions.get().added());
		return BiomeParameters.caveTargets(regions.get().island(), FiniteBiomeSource::idOf, regions.get().settings(), excluded);
	}

	/** The same lookup as in the world, before the land biomes are handed to a single biome. */
	private String biomeAt(int region, float[] climate, float depth) {
		return idOf(find(regions.get().enabled(), region, climate, depth));
	}

	private Holder<Biome> find(List<Climate.ParameterList<Holder<Biome>>> regions, int region, float[] climate, float depth) {
		return find(regions, region, Climate.target(climate[ClimateParameter.TEMPERATURE.ordinal()],
				climate[ClimateParameter.HUMIDITY.ordinal()], climate[ClimateParameter.CONTINENTALNESS.ordinal()],
				climate[ClimateParameter.EROSION.ordinal()], depth, climate[ClimateParameter.WEIRDNESS.ordinal()]));
	}

	/** Where a mod's region holds a placeholder, vanilla's region decides at the same climate, as with TerraBlender. */
	private Holder<Biome> find(List<Climate.ParameterList<Holder<Biome>>> regions, int region, Climate.TargetPoint target) {
		Holder<Biome> biome = regions.get(region).findValue(target);
		if (region != TargetBox.VANILLA_REGION && biome.unwrapKey().filter(placeholderKeys::contains).isPresent()) {
			return regions.get(TargetBox.VANILLA_REGION).findValue(target);
		}
		return biome;
	}

	/** Whether the structure may only generate above a low foundation, see {@link MansionFoundation}. */
	public boolean needsLowFoundation(Structure structure) {
		return !steepMansionsAllowed && mansionStructures.contains(structure);
	}

	public void setMansionStructures(Set<Structure> structures) {
		mansionStructures = structures;
	}

	public void allowSteepMansions() {
		steepMansionsAllowed = true;
	}

	private static String idOf(Holder<Biome> biome) {
		return biome.unwrapKey().orElseThrow(() -> new IllegalStateException("Biome without registry key: " + biome)).identifier().toString();
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return BiomeParameters.entries(inWorld.get().worldParameters()).map(Pair::getSecond).filter(biome -> !placeholders.contains(idOf(biome))).distinct();
	}

	//? if >=26.1 {
	@Override
	public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
		BiomeLayout layout = layouts.current().orElse(null);
		return (quartX, quartY, quartZ) -> biomeAt(layout, quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ));
	}

	/** Samples the climate of the whole chunk as one volume, like vanilla's multi-noise source. */
	@Override
	public NoiseBiomeResolver createResolverForChunk(Climate.Sampler sampler, int minQuartX, int minQuartY, int minQuartZ,
			int quartSizeX, int quartSizeY, int quartSizeZ) {
		BiomeLayout layout = layouts.current().orElse(null);
		DensityVolume volume = new DensityVolume(quartSizeX, quartSizeY, quartSizeZ, QuartPos.toBlock(minQuartX), QuartPos.toBlock(minQuartY),
				QuartPos.toBlock(minQuartZ), 4, 4, 4);
		DensityBuffer[] values = Stream.of(sampler.temperature(), sampler.humidity(), sampler.continentalness(), sampler.erosion(),
				sampler.depth(), sampler.weirdness()).map(bound -> sample(bound, volume)).toArray(DensityBuffer[]::new);
		return (quartX, quartY, quartZ) -> {
			int i = volume.indexUnchecked(quartX - minQuartX, quartY - minQuartY, quartZ - minQuartZ);
			Climate.TargetPoint point = Climate.target(values[0].get(i), values[1].get(i), values[2].get(i), values[3].get(i),
					values[4].get(i), values[5].get(i));
			return biomeAt(layout, quartX, quartY, quartZ, point);
		};
	}

	private static DensityBuffer sample(DensitySampler.Bound bound, DensityVolume volume) {
		DensityBuffer buffer = DensityBuffer.createUnpooled(volume.size());
		bound.sampleVolume(buffer, volume);
		return buffer;
	}
	//?} else {
	/*@Override
	public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
		return biomeAt(quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ));
	}
	*///?}

	/** The biome at a climate already sampled there, for callers that also read the climate. */
	public Holder<Biome> biomeAt(int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		return biomeAt(layouts.current().orElse(null), quartX, quartY, quartZ, point);
	}

	/**
	 * The biome for the terrain's climate as biomes are chosen with it: the terrain shift of cell cores in steps
	 * ({@link BiomeLayout#biomeShiftCorrection}), ocean biomes off the coast and the cave spots below the surface.
	 */
	private Holder<Biome> biomeAt(@Nullable BiomeLayout layout, int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		if (layout == null) {
			return find(inWorld.get().worldParameters(), TargetBox.VANILLA_REGION, point);
		}
		LookupClimate lookup = lookupClimate(layout, quartX, quartY, quartZ, point);
		IslandParameters parameters = islandParameters.computeIfAbsent(layout.statistics().leftOut(), this::islandParameters);
		Holder<Biome> biome = find(parameters.all(), lookup.region(), lookup.climate(), lookup.depth());
		if (windsweptInCellsOnly && !lookup.windsweptCell() && isWindswept(biome)) {
			return find(parameters.outsideWindswept(), lookup.region(), lookup.climate(), lookup.depth());
		}
		if (!modOceans.get().biomes().isEmpty() && biome.is(BiomeTags.IS_OCEAN)) {
			return oceanAt(layout, parameters.all(), biome, lookup, QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ));
		}
		return biome;
	}

	/** Vanilla's ocean, or that of a mod in the patches of its region; only an ocean ever replaces the one found. */
	private Holder<Biome> oceanAt(BiomeLayout layout, List<Climate.ParameterList<Holder<Biome>>> parameters, Holder<Biome> found,
			LookupClimate lookup, int blockX, int blockZ) {
		int region = layout.oceanRegion(modOceans.get().regions(), blockX, blockZ);
		if (region != TargetBox.VANILLA_REGION) {
			Holder<Biome> modOcean = find(parameters, region, lookup.climate(), lookup.depth());
			if (modOceans.get().biomes().contains(modOcean)) {
				return modOcean;
			}
		}
		if (lookup.region() == TargetBox.VANILLA_REGION) {
			return found;
		}
		Holder<Biome> vanilla = find(parameters, TargetBox.VANILLA_REGION, lookup.climate(), lookup.depth());
		return vanilla.is(BiomeTags.IS_OCEAN) ? vanilla : found;
	}

	private boolean isWindswept(Holder<Biome> biome) {
		for (ResourceKey<Biome> key : windsweptKeys.get()) {
			if (biome.is(key)) {
				return true;
			}
		}
		return false;
	}

	/** The climate and region a biome is chosen with, see {@link #biomeAt}. */
	private record LookupClimate(int region, float[] climate, float depth, boolean windsweptCell) {
	}

	private static LookupClimate lookupClimate(BiomeLayout layout, int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		int blockX = QuartPos.toBlock(quartX);
		int blockZ = QuartPos.toBlock(quartZ);
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		float[] climate = unquantized(point);
		for (ClimateParameter parameter : ClimateParameter.TERRAIN_SHAPING) {
			climate[parameter.ordinal()] += layout.biomeShiftCorrection(parameter, cell);
		}
		int continentalness = ClimateParameter.CONTINENTALNESS.ordinal();
		climate[continentalness] = layout.shape().biomeContinentalness(climate[continentalness], cell.coastPosition());
		float depth = Climate.unquantizeCoord(point.depth());
		int region = layout.region(cell);
		CaveSpots.Spot spot = layout.caveSpots().spotAt(blockX, blockZ);
		int blockY = QuartPos.toBlock(quartY);
		// A cave spot keeps the region of its biome, which can differ from the land above.
		if (spot != null && spot.appliesAt(depth, blockY)) {
			depth = spot.apply(climate, depth);
			region = spot.box().region();
		}
		return new LookupClimate(region, climate, depth, layout.isWindsweptCell(cell));
	}

	private static float[] unquantized(Climate.TargetPoint point) {
		long[] quantized = {point.temperature(), point.humidity(), point.continentalness(), point.erosion(), point.weirdness()};
		float[] climate = new float[ClimateParameter.COUNT];
		for (ClimateParameter parameter : ClimateParameter.values()) {
			climate[parameter.ordinal()] = Climate.unquantizeCoord(quantized[parameter.ordinal()]);
		}
		return climate;
	}

	//? if >26.3 {
	@Override
	public void addDebugInfo(BiConsumer<String, String> addFact, BlockPos feetPos, Climate.Sampler sampler) {
		builderFacts(feetPos, sampler).forEach((label, value) -> addFact.accept("(BB) " + label, value));
		islandFacts(feetPos, sampler).forEach((label, value) -> addFact.accept("Finisterra " + label, value));
	}
	//?} else {
	/*@Override
	public void addDebugInfo(List<String> result, BlockPos feetPos, Climate.Sampler sampler) {
		StringBuilder line = new StringBuilder("Biome builder");
		builderFacts(feetPos, sampler).forEach((label, value) -> line.append(' ').append(label).append(": ").append(value));
		result.add(line.toString());
		islandFacts(feetPos, sampler).forEach((label, value) -> result.add("Finisterra " + label + ": " + value));
	}
	*///?}

	/** The island's own F3 lines, see {@link DebugFacts}; none before the layout exists. */
	private Map<String, String> islandFacts(BlockPos feetPos, Climate.Sampler sampler) {
		return layouts.current().map(layout -> {
			int quartX = QuartPos.fromBlock(feetPos.getX());
			int quartY = QuartPos.fromBlock(feetPos.getY());
			int quartZ = QuartPos.fromBlock(feetPos.getZ());
			String biome = idOf(biomeAt(layout, quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ)));
			return DebugFacts.at(layout, settings, feetPos.getX(), feetPos.getZ(), biome);
		}).orElse(Map.of());
	}

	/** For F3, as vanilla's multi-noise source, but with the climate the island chooses biomes with. */
	private Map<String, String> builderFacts(BlockPos feetPos, Climate.Sampler sampler) {
		int quartX = QuartPos.fromBlock(feetPos.getX());
		int quartY = QuartPos.fromBlock(feetPos.getY());
		int quartZ = QuartPos.fromBlock(feetPos.getZ());
		Climate.TargetPoint point = sampler.sample(quartX, quartY, quartZ);
		float[] climate = layouts.current().map(layout -> lookupClimate(layout, quartX, quartY, quartZ, point).climate())
				.orElseGet(() -> unquantized(point));
		OverworldBiomeBuilder builder = new OverworldBiomeBuilder();
		Map<String, String> facts = new LinkedHashMap<>();
		float peaksAndValleys = NoiseRouterData.peaksAndValleys(climate[ClimateParameter.WEIRDNESS.ordinal()]);
		facts.put("Peaks/Valleys", OverworldBiomeBuilder.getDebugStringForPeaksAndValleys(peaksAndValleys));
		facts.put("Continents", builder.getDebugStringForContinentalness(climate[ClimateParameter.CONTINENTALNESS.ordinal()]));
		facts.put("Erosion", builder.getDebugStringForErosion(climate[ClimateParameter.EROSION.ordinal()]));
		facts.put("Temperature", builder.getDebugStringForTemperature(climate[ClimateParameter.TEMPERATURE.ordinal()]));
		facts.put("Humidity", builder.getDebugStringForHumidity(climate[ClimateParameter.HUMIDITY.ordinal()]));
		return facts;
	}
}

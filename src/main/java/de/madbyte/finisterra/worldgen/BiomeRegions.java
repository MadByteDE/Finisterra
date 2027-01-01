package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.compat.BiomeMods;
import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.biome.BiomeTarget;
import de.madbyte.finisterra.worldgen.biome.CaveTarget;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.TargetBox;
import de.madbyte.finisterra.worldgen.biome.WindsweptBiomes;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;

/**
 * The biomes of a finite world by region: index 0 vanilla, then the biome mods the world was created with. Biome tags are bound later
 * than the lists, so only what the layout or the settings screen asks for reads them.
 */
public final class BiomeRegions {
	private final FiniteWorldSettings settings;
	private final Holder<MultiNoiseBiomeSourceParameterList> parameters;
	/** Empty for a world about to be created. */
	private final Optional<List<String>> storedRegions;
	private final Optional<List<String>> storedWindswept;
	private final HolderGetter<Biome> biomes;
	/** For volcanoes without "volcano" in their id. */
	private static final TagKey<Biome> VOLCANOES = TagKey.create(Registries.BIOME, Finisterra.id("volcanoes"));
	private static final int VOLCANOES_IN_HOLLOWS_SINCE_WORLDGEN_VERSION = 5;

	/** Where a region of a biome mod leaves the choice to vanilla. */
	private final Set<String> placeholders = BiomeMods.placeholders();
	private final Set<ResourceKey<Biome>> placeholderKeys = placeholders.stream().map(BiomeRegions::keyOf).collect(Collectors.toSet());
	// Lazy: the parameter list may not be bound yet while the world preset is decoded.
	private final Supplier<Loaded> loaded = Suppliers.memoize(this::load);
	// Built on first use: every new list builds vanilla's search tree, and the settings screen needs neither.
	private final Supplier<List<Climate.ParameterList<Holder<Biome>>>> island = Suppliers.memoize(() -> BiomeParameters.withCaveContinentalnessShift(
			byRegion(), BiomeRegions::idOf, FiniteNoiseSettings.CAVE_CONTINENTALNESS_SHIFT));
	private final Supplier<List<Climate.ParameterList<Holder<Biome>>>> enabled = Suppliers.memoize(() -> withoutDisabled(settings()));
	private final Supplier<List<String>> windsweptBiomes = Suppliers.memoize(this::findWindsweptBiomes);
	private final Supplier<List<ResourceKey<Biome>>> windsweptKeys = Suppliers.memoize(() -> windsweptBiomes().stream()
			.map(BiomeRegions::keyOf)
			.toList());

	BiomeRegions(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters, Optional<List<String>> storedRegions,
			Optional<List<String>> storedWindswept, HolderGetter<Biome> biomes) {
		this.settings = settings;
		this.parameters = parameters;
		this.storedRegions = storedRegions.map(List::copyOf);
		this.storedWindswept = storedWindswept.map(List::copyOf);
		this.biomes = biomes;
	}

	/** For a world about to be created. */
	BiomeRegions withSettings(FiniteWorldSettings newSettings) {
		return new BiomeRegions(newSettings, parameters, storedRegions, storedWindswept, biomes);
	}

	BiomeRegions asNewWorld() {
		return new BiomeRegions(settings, parameters, Optional.empty(), Optional.empty(), biomes);
	}

	/**
	 * @param available regions of the loaded biome mods, used or not
	 * @param used      regions the world uses, in the order of their index after vanilla's 0
	 * @param byRegion  parameter lists by region index
	 * @param settings  see {@link #withLandBiome}
	 * @param added     biomes that came after the world was created: without cells or cave spots, so the world keeps its layout
	 */
	private record Loaded(List<BiomeRegion> available, List<BiomeRegion> used, List<Climate.ParameterList<Holder<Biome>>> byRegion,
			FiniteWorldSettings settings, Set<String> added) {
	}

	private Loaded load() {
		List<BiomeRegion> available = BiomeMods.regions(biomes, parameters.value().parameters(), settings.worldgenVersion());
		// The stored regions in their order, as far as their mods are loaded; all loaded ones for a new world.
		List<BiomeRegion> used = storedRegions.map(ids -> ids.stream()
				.flatMap(id -> available.stream().filter(region -> region.id().equals(id)).findFirst().stream())
				.toList()).orElse(available);
		List<Climate.ParameterList<Holder<Biome>>> byRegion = Stream.concat(Stream.of(parameters.value().parameters()),
				used.stream().map(BiomeRegion::parameters)).toList();
		Set<String> added = storedRegions.isEmpty() ? Set.of() : biomeIds(byRegion).stream()
				.filter(biome -> !settings.biomeRules().containsKey(biome))
				.collect(Collectors.toUnmodifiableSet());
		return new Loaded(available, used, byRegion, withLandBiome(byRegion), added);
	}

	/** Without an enabled land biome the world uses every biome. */
	private FiniteWorldSettings withLandBiome(List<Climate.ParameterList<Holder<Biome>>> byRegion) {
		if (hasLandBiome(byRegion, settings)) {
			return settings;
		}
		Finisterra.LOGGER.warn("No land biome is enabled; the world uses all biomes");
		return settings.withAllBiomesEnabled();
	}

	public boolean usesAllBiomes() {
		return settings() != settings;
	}

	/** The settings the biomes follow, see {@link #usesAllBiomes}. */
	FiniteWorldSettings settings() {
		return loaded.get().settings();
	}

	Holder<MultiNoiseBiomeSourceParameterList> parameters() {
		return parameters;
	}

	boolean isStored() {
		return storedRegions.isPresent();
	}

	/** Regions of mods, by region index. */
	public List<String> ids() {
		return loaded.get().used().stream().map(BiomeRegion::id).toList();
	}

	/** Regions whose mod is missing now; new chunks then do not match the existing ones. */
	public List<String> missing() {
		Set<String> available = loaded.get().available().stream().map(BiomeRegion::id).collect(Collectors.toSet());
		return storedRegions.orElse(List.of()).stream().filter(region -> !available.contains(region)).toList();
	}

	/** Disabled ones included. */
	public List<String> biomeIds() {
		return biomeIds(byRegion());
	}

	/** Placeholders left out. */
	public List<String> modBiomeIds() {
		return biomeIds(loaded.get().used().stream().map(BiomeRegion::parameters).toList());
	}

	private List<String> biomeIds(List<Climate.ParameterList<Holder<Biome>>> lists) {
		return BiomeParameters.entries(lists).map(entry -> idOf(entry.getSecond()))
				.filter(biome -> !placeholders.contains(biome)).distinct().toList();
	}

	List<String> biomeIdsWithRules() {
		Set<String> added = loaded.get().added();
		return biomeIds().stream().filter(biome -> !added.contains(biome)).toList();
	}

	Set<String> placeholders() {
		return placeholders;
	}

	/** Disabled biomes included. */
	List<Climate.ParameterList<Holder<Biome>>> byRegion() {
		return loaded.get().byRegion();
	}

	Stream<Pair<Climate.ParameterPoint, Holder<Biome>>> entries() {
		return BiomeParameters.entries(byRegion());
	}

	/** With the cave biomes shifted against the land bias. */
	private List<Climate.ParameterList<Holder<Biome>>> island() {
		return island.get();
	}

	List<Climate.ParameterList<Holder<Biome>>> enabled() {
		return enabled.get();
	}

	/** The biomes left out hand their climate to others like disabled ones; none is left out if no land would remain. */
	List<Climate.ParameterList<Holder<Biome>>> without(Set<String> leftOut) {
		FiniteWorldSettings without = settings().withBiomesDisabled(leftOut);
		boolean landRequired = settings.worldgenVersion() >= BiomeParameters.SEA_AND_LAND_APART_SINCE_WORLDGEN_VERSION;
		return landRequired && !hasLandBiome(byRegion(), without) ? enabled() : withoutDisabled(without);
	}

	private List<Climate.ParameterList<Holder<Biome>>> withoutDisabled(FiniteWorldSettings biomeSettings) {
		return BiomeParameters.withoutDisabledBiomes(island(), BiomeRegions::idOf, biomeSettings, noSubstitutes());
	}

	private boolean hasLandBiome(List<Climate.ParameterList<Holder<Biome>>> lists, FiniteWorldSettings biomeSettings) {
		return BiomeParameters.hasEnabledLandBiome(lists, BiomeRegions::idOf, biomeSettings, noSubstitutes());
	}

	private Set<String> noSubstitutes() {
		Set<String> excluded = new HashSet<>(BiomeParameters.LINEAR_BIOMES);
		excluded.addAll(placeholders);
		return excluded;
	}

	/** Missing in a saved world means vanilla's, see {@link WindsweptBiomes}. */
	List<String> windsweptBiomes() {
		return windsweptBiomes.get();
	}

	private List<String> findWindsweptBiomes() {
		return storedWindswept.or(() -> storedRegions.map(stored -> List.copyOf(WindsweptBiomes.VANILLA)))
				.orElseGet(() -> BiomeParameters.windsweptBiomes(byRegion(), BiomeRegions::idOf));
	}

	boolean isWindswept(Holder<Biome> biome) {
		for (ResourceKey<Biome> key : windsweptKeys.get()) {
			if (biome.is(key)) {
				return true;
			}
		}
		return false;
	}

	/** Vanilla's and those that mods tag as beach or river. */
	Set<String> linearBiomes() {
		Set<String> linear = new HashSet<>(BiomeParameters.LINEAR_BIOMES);
		entries().map(Pair::getSecond)
				.filter(biome -> biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER))
				.forEach(biome -> linear.add(idOf(biome)));
		return linear;
	}

	/** Placeholders included, which never become targets. */
	Set<String> withoutCells() {
		// The cave shift moves no surface entry across the coast, so the unshifted lists give the same set.
		Set<String> without = BiomeParameters.withoutCells(byRegion(), BiomeRegions::idOf, linearBiomes());
		without.addAll(placeholders);
		return without;
	}

	Set<String> cellBiomes() {
		return BiomeParameters.cellBiomes(island(), BiomeRegions::idOf, withoutCells());
	}

	/** Read when the layout is created, when the biome tags are bound. */
	List<BiomeTarget> cellTargets() {
		Set<String> without = withoutCells();
		without.addAll(loaded.get().added());
		Set<String> volcanoes = volcanoes().keySet();
		return BiomeParameters.cellTargets(island(), BiomeRegions::idOf, settings(), without, Set.copyOf(windsweptBiomes())).stream()
				.map(target -> volcanoes.contains(target.biome()) ? target.onlyInHollow() : target)
				.toList();
	}

	/** Lava lakes look wrong on slopes and peaks, so volcanoes only get spots in hollows, unless they are required. */
	Map<String, Holder<Biome>> volcanoes() {
		if (settings.worldgenVersion() < VOLCANOES_IN_HOLLOWS_SINCE_WORLDGEN_VERSION) {
			return Map.of();
		}
		return entries().map(Pair::getSecond).distinct()
				.filter(biome -> idOf(biome).contains("volcano") || biome.is(VOLCANOES))
				.filter(biome -> settings().ruleFor(idOf(biome)).tier() != BiomeTier.REQUIRED)
				.collect(Collectors.toMap(BiomeRegions::idOf, Function.identity()));
	}

	List<CaveTarget> caveTargets() {
		Set<String> excluded = new HashSet<>(placeholders);
		excluded.addAll(loaded.get().added());
		return BiomeParameters.caveTargets(island(), BiomeRegions::idOf, settings(), excluded);
	}

	Holder<Biome> find(List<Climate.ParameterList<Holder<Biome>>> lists, int region, float[] climate, float depth) {
		return find(lists, region, Climate.target(climate[ClimateParameter.TEMPERATURE.ordinal()],
				climate[ClimateParameter.HUMIDITY.ordinal()], climate[ClimateParameter.CONTINENTALNESS.ordinal()],
				climate[ClimateParameter.EROSION.ordinal()], depth, climate[ClimateParameter.WEIRDNESS.ordinal()]));
	}

	/** Where a mod's region holds a placeholder, vanilla's region decides at the same climate, as with TerraBlender. */
	Holder<Biome> find(List<Climate.ParameterList<Holder<Biome>>> lists, int region, Climate.TargetPoint target) {
		Holder<Biome> biome = lists.get(region).findValue(target);
		if (region != TargetBox.VANILLA_REGION && biome.unwrapKey().filter(placeholderKeys::contains).isPresent()) {
			return lists.get(TargetBox.VANILLA_REGION).findValue(target);
		}
		return biome;
	}

	static String idOf(Holder<Biome> biome) {
		return biome.unwrapKey().orElseThrow(() -> new IllegalStateException("Biome without registry key: " + biome)).identifier().toString();
	}

	private static ResourceKey<Biome> keyOf(String id) {
		return ResourceKey.create(Registries.BIOME, Identifier.parse(id));
	}
}

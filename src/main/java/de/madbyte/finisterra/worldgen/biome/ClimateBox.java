package de.madbyte.finisterra.worldgen.biome;

import java.util.Optional;

/** Climate ranges in which the lookup selects a biome. */
public record ClimateBox(ClimateRange temperature, ClimateRange humidity, ClimateRange continentalness, ClimateRange erosion,
		ClimateRange weirdness) {
	public static final ClimateBox UNCONSTRAINED = new ClimateBox(ClimateRange.FULL, ClimateRange.FULL, ClimateRange.FULL, ClimateRange.FULL,
			ClimateRange.FULL);

	public ClimateRange get(ClimateParameter parameter) {
		return switch (parameter) {
			case TEMPERATURE -> temperature;
			case HUMIDITY -> humidity;
			case CONTINENTALNESS -> continentalness;
			case EROSION -> erosion;
			case WEIRDNESS -> weirdness;
		};
	}

	public ClimateBox with(ClimateParameter parameter, ClimateRange range) {
		return new ClimateBox(
				parameter == ClimateParameter.TEMPERATURE ? range : temperature,
				parameter == ClimateParameter.HUMIDITY ? range : humidity,
				parameter == ClimateParameter.CONTINENTALNESS ? range : continentalness,
				parameter == ClimateParameter.EROSION ? range : erosion,
				parameter == ClimateParameter.WEIRDNESS ? range : weirdness);
	}

	/** Empty unless the union is a box itself. Vanilla splits the climate space finely, so merging makes placing a biome much cheaper. */
	public Optional<ClimateBox> mergedWith(ClimateBox other) {
		ClimateParameter differing = null;
		for (ClimateParameter parameter : ClimateParameter.values()) {
			if (!get(parameter).equals(other.get(parameter))) {
				if (differing != null) {
					return Optional.empty();
				}
				differing = parameter;
			}
		}
		if (differing == null) {
			return Optional.of(this);
		}
		ClimateRange own = get(differing);
		ClimateRange theirs = other.get(differing);
		if (own.max() < theirs.min() || theirs.max() < own.min()) {
			return Optional.empty();
		}
		return Optional.of(with(differing, new ClimateRange(Math.min(own.min(), theirs.min()), Math.max(own.max(), theirs.max()))));
	}

	/** Larger means more vanilla terrain fits into the box. */
	public double terrainFreedom() {
		return (double) continentalness.width() * erosion.width() * weirdness.width();
	}
}

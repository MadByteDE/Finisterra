package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;

import java.util.List;
import java.util.function.BiFunction;

/**
 * The profiles the screen offers.
 *
 * @param start   starting values of new worlds, which profiles are applied to and saved against
 * @param entries the profiles in display order
 * @param applyTo a profile applied to the starting values, or to these with changes by hand
 */
public record ProfileChoice(FiniteWorldSettings start, List<Profiles.Entry> entries,
		BiFunction<Profiles.Entry, FiniteWorldSettings, FiniteWorldSettings> applyTo) {
}

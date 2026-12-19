package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;

import java.util.List;
import java.util.function.BiFunction;

/**
 * The profiles the screen offers.
 *
 * @param start   the starting values of new worlds, which profiles are applied to and saved against
 * @param applyTo a profile applied to other values: the starting ones, or these with changes by hand
 */
public record ProfileChoice(FiniteWorldSettings start, List<Profiles.Entry> entries,
		BiFunction<Profiles.Entry, FiniteWorldSettings, FiniteWorldSettings> applyTo) {
}

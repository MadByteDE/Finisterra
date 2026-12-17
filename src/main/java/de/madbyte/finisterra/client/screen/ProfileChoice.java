package de.madbyte.finisterra.client.screen;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;

import java.util.List;
import java.util.function.Function;

/**
 * The profiles the screen offers.
 *
 * @param start the starting values of new worlds, which profiles are applied to and saved against
 * @param settingsOf a profile applied to them
 */
public record ProfileChoice(FiniteWorldSettings start, List<Profiles.Entry> entries, Function<Profiles.Entry, FiniteWorldSettings> settingsOf) {
}

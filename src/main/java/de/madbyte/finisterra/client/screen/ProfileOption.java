package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.api.controller.CyclingListControllerBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The profile at the top of the world tab, a cycling list of profile ids. Picking one sets every option to the profile
 * applied to the starting values. After every change by hand it shows the profile the values equal, otherwise "custom
 * settings": the empty id, which is not in the list, so it is shown but never picked (cycling on from it starts at the first).
 */
final class ProfileOption {
	private final List<Profiles.Entry> entries;
	private final Function<Profiles.Entry, FiniteWorldSettings> apply;
	private final Consumer<FiniteWorldSettings> setOptions;
	/** Enabled biomes per mod as set so far. */
	private final Component biomeOverview;
	private static final String CUSTOM = "";
	/** The last line of the description: what the chosen profile does. */
	private final MutableComponent chosenDescription = Component.empty();
	/** Settings of each profile, applied once. */
	private final Map<Profiles.Entry, FiniteWorldSettings> applied = new HashMap<>();
	private String value = CUSTOM;
	private boolean applying;
	private Option<String> option;

	/**
	 * @param apply      the profile applied to the starting values, as the screen would save them
	 * @param setOptions sets every other option to these settings
	 */
	ProfileOption(List<Profiles.Entry> entries, Function<Profiles.Entry, FiniteWorldSettings> apply, Consumer<FiniteWorldSettings> setOptions,
			Component biomeOverview) {
		this.entries = entries;
		this.apply = apply;
		this.setOptions = setOptions;
		this.biomeOverview = biomeOverview;
	}

	Option<String> build(FiniteWorldSettings saved) {
		value = idFor(saved);
		describe(value);
		option = Option.<String>createBuilder()
				.name(Component.translatable(KEY + "profile"))
				.description(OptionDescription.of(Component.translatable(KEY + "profile.description"), Component.empty(), chosenDescription,
						Component.empty(), biomeOverview))
				.binding(value, () -> value, chosen -> value = chosen)
				.controller(self -> CyclingListControllerBuilder.create(self).values(entries.stream().map(Profiles.Entry::id).toList())
						.formatValue(this::name))
				.addListener((self, event) -> {
					if (event == OptionEventListener.Event.STATE_CHANGE) {
						choose(self.pendingValue());
					}
				})
				.build();
		return option;
	}

	/** @param pending the values set so far */
	void watch(Collection<Option<?>> options, Supplier<FiniteWorldSettings> pending) {
		options.forEach(other -> other.addEventListener((self, event) -> {
			if (event == OptionEventListener.Event.STATE_CHANGE && !applying) {
				String id = idFor(pending.get());
				if (!id.equals(option.pendingValue())) {
					showOnly(id);
				}
			}
		}));
	}

	/** The first profile these settings equal, otherwise custom settings. */
	private String idFor(FiniteWorldSettings settings) {
		return entries.stream().filter(entry -> applied(entry).equals(settings)).findFirst().map(Profiles.Entry::id).orElse(CUSTOM);
	}

	private FiniteWorldSettings applied(Profiles.Entry entry) {
		return applied.computeIfAbsent(entry, apply);
	}

	private void choose(String id) {
		describe(id);
		Optional<Profiles.Entry> entry = find(id);
		if (entry.isPresent() && !applying) {
			applying = true;
			try {
				setOptions.accept(applied(entry.get()));
			} finally {
				applying = false;
			}
		}
	}

	/** Shows the profile without applying it again. */
	private void showOnly(String id) {
		applying = true;
		try {
			option.requestSet(id);
		} finally {
			applying = false;
		}
	}

	private void describe(String id) {
		chosenDescription.getSiblings().clear();
		find(id).flatMap(Profiles.Entry::description).ifPresent(chosenDescription::append);
	}

	private Optional<Profiles.Entry> find(String id) {
		return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
	}

	private Component name(String id) {
		return find(id).map(Profiles.Entry::name).orElseGet(() -> Component.translatable(KEY + "profile.custom"));
	}
}

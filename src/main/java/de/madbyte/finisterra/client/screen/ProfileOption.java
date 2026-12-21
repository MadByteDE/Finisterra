package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.gui.controllers.cycling.ICyclingController;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The profile at the top of the world tab, cycling through the profile ids. Picking one sets every option to the profile
 * applied to the starting values, keeping the changes made by hand that it does not set itself; while the values differ
 * from the profile it reads "(modified)". "Custom settings" is the empty id for starting values that equal no profile: not
 * in the list, so it is shown but never picked (cycling on from it starts at the first).
 */
final class ProfileOption {
	private static final String CUSTOM = "";
	private final List<Profiles.Entry> entries;
	private final FiniteWorldSettings start;
	private final Function<Profiles.Entry, FiniteWorldSettings> apply;
	private final BiFunction<Profiles.Entry, FiniteWorldSettings, FiniteWorldSettings> keepingChanges;
	private final Consumer<FiniteWorldSettings> setOptions;
	/** The island preview, above the description. */
	private final IslandPreview preview;
	/** The last line of the description: what the chosen profile does. */
	private final MutableComponent chosenDescription = Component.empty();
	/** Settings of each profile, applied once. */
	private final Map<Profiles.Entry, FiniteWorldSettings> applied = new HashMap<>();
	private String value = CUSTOM;
	/** The profile picked last, whose values the changes by hand are made over. */
	private String selected = CUSTOM;
	private boolean modified;
	private boolean applying;
	private Option<String> option;

	/**
	 * @param start          the starting values, as the screen would save them
	 * @param apply          the profile applied to the starting values, likewise
	 * @param keepingChanges the profile applied to the starting values with the changes made by hand over the given values
	 * @param setOptions     sets every other option to these settings
	 */
	ProfileOption(List<Profiles.Entry> entries, FiniteWorldSettings start, Function<Profiles.Entry, FiniteWorldSettings> apply,
			BiFunction<Profiles.Entry, FiniteWorldSettings, FiniteWorldSettings> keepingChanges, Consumer<FiniteWorldSettings> setOptions,
			IslandPreview preview) {
		this.entries = new ArrayList<>(entries);
		this.start = start;
		this.apply = apply;
		this.keepingChanges = keepingChanges;
		this.setOptions = setOptions;
		this.preview = preview;
	}

	Option<String> build(FiniteWorldSettings saved) {
		value = entries.stream().filter(entry -> applied(entry).equals(saved)).findFirst().map(Profiles.Entry::id).orElse(CUSTOM);
		selected = value;
		describe(value);
		option = Option.<String>createBuilder()
				.name(Component.translatable(KEY + "profile"))
				.description(ScreenOptions.description(preview, chosenDescription, Component.empty(), Component.translatable(KEY + "profile.description")))
				.binding(value, () -> value, chosen -> value = chosen)
				.customController(ProfileCycling::new)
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
				modified = !pending.get().equals(valuesOf(selected));
			}
		}));
	}

	private FiniteWorldSettings valuesOf(String id) {
		return find(id).map(this::applied).orElse(start);
	}

	private FiniteWorldSettings applied(Profiles.Entry entry) {
		return applied.computeIfAbsent(entry, apply);
	}

	private void choose(String id) {
		describe(id);
		Optional<Profiles.Entry> entry = find(id);
		if (entry.isPresent() && !applying) {
			FiniteWorldSettings settings = keepingChanges.apply(entry.get(), valuesOf(selected));
			modified = !settings.equals(applied(entry.get()));
			whileApplying(() -> setOptions.accept(settings));
		}
		selected = id;
	}

	/** Runs the change with the listeners quiet, so that the options it sets neither apply nor mark a profile again. */
	private void whileApplying(Runnable change) {
		applying = true;
		try {
			change.run();
		} finally {
			applying = false;
		}
	}

	private void describe(String id) {
		chosenDescription.getSiblings().clear();
		find(id).flatMap(Profiles.Entry::description).ifPresent(chosenDescription::append);
	}

	/** Adds a profile saved just now from these values, or replaces the one of the same id, and shows it as picked. */
	void add(Profiles.Entry entry, FiniteWorldSettings pending) {
		entries.removeIf(old -> old.id().equals(entry.id()));
		applied.keySet().removeIf(old -> old.id().equals(entry.id()));
		entries.add(entry);
		whileApplying(() -> option.requestSet(entry.id()));
		modified = !pending.equals(applied(entry));
	}

	private Optional<Profiles.Entry> find(String id) {
		return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
	}

	private Component name(String id) {
		Optional<Component> name = find(id).map(Profiles.Entry::name);
		if (name.isEmpty()) {
			return Component.translatable(KEY + "profile.custom");
		}
		return modified && id.equals(selected) ? Component.translatable(KEY + "profile.modified", name.get()) : name.get();
	}

	/** Cycles through the profiles; unlike YACL's list it sees profiles added later. */
	private final class ProfileCycling implements ICyclingController<String> {
		private final Option<String> option;

		ProfileCycling(Option<String> option) {
			this.option = option;
		}

		@Override
		public Option<String> option() {
			return option;
		}

		@Override
		public Component formatValue() {
			return name(option.pendingValue());
		}

		@Override
		public void setPendingValue(int index) {
			option.requestSet(entries.get(index).id());
		}

		@Override
		public int getPendingValue() {
			return entries.indexOf(find(option.pendingValue()).orElse(null));
		}

		@Override
		public int getCycleLength() {
			return entries.size();
		}
	}
}

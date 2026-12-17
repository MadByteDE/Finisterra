package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.Profiles;

import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionEventListener;
import dev.isxander.yacl3.gui.controllers.cycling.ICyclingController;
import dev.isxander.yacl3.gui.image.ImageRenderer;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The profile at the top of the world tab, cycling through the profile ids. Picking one sets every option to the profile
 * applied to the starting values. After every change by hand it shows the profile the values equal, otherwise "custom
 * settings": the empty id, which is not in the list, so it is shown but never picked (cycling on from it starts at the first).
 */
final class ProfileOption {
	private static final String CUSTOM = "";
	private final List<Profiles.Entry> entries;
	private final Function<Profiles.Entry, FiniteWorldSettings> apply;
	private final Consumer<FiniteWorldSettings> setOptions;
	/** Enabled biomes per mod as set so far. */
	private final Component biomeOverview;
	/** The island preview, above the description. */
	private final ImageRenderer preview;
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
			Component biomeOverview, ImageRenderer preview) {
		this.entries = new ArrayList<>(entries);
		this.apply = apply;
		this.setOptions = setOptions;
		this.biomeOverview = biomeOverview;
		this.preview = preview;
	}

	Option<String> build(FiniteWorldSettings saved) {
		value = idFor(saved);
		describe(value);
		option = Option.<String>createBuilder()
				.name(Component.translatable(KEY + "profile"))
				.description(OptionDescription.createBuilder()
						.text(Component.translatable(KEY + "profile.description"), Component.empty(), chosenDescription, Component.empty(), biomeOverview)
						.customImage(preview)
						.build())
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
			whileApplying(() -> setOptions.accept(applied(entry.get())));
		}
	}

	/** Shows the profile without applying it again. */
	private void showOnly(String id) {
		whileApplying(() -> option.requestSet(id));
	}

	/** Runs the change with the listeners quiet, so that the options it sets neither apply nor show a profile again. */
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

	/** Adds a profile saved just now, or replaces the one of the same id, and shows it if the values equal it. */
	void add(Profiles.Entry entry, FiniteWorldSettings pending) {
		entries.removeIf(old -> old.id().equals(entry.id()));
		applied.keySet().removeIf(old -> old.id().equals(entry.id()));
		entries.add(entry);
		showOnly(idFor(pending));
	}

	private Optional<Profiles.Entry> find(String id) {
		return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
	}

	private Component name(String id) {
		return find(id).map(Profiles.Entry::name).orElseGet(() -> Component.translatable(KEY + "profile.custom"));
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

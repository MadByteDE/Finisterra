package de.madbyte.finisterra.client.screen;

import dev.isxander.yacl3.api.Binding;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The drafts the options work with: they read the source and reset to the defaults; their setters write to the target.
 * Both are the saved draft, except while the values set so far are exported (target) or a profile is applied (source).
 */
final class Drafts {
	final SettingsDraft saved;
	final SettingsDraft defaults;
	SettingsDraft target;
	SettingsDraft source;

	Drafts(SettingsDraft saved, SettingsDraft defaults) {
		this.saved = saved;
		this.defaults = defaults;
		this.target = saved;
		this.source = saved;
	}

	/** Binds an option to a field of the drafts: its default from the defaults, read from the source, written to the target. */
	<T> Binding<T> bind(Function<SettingsDraft, T> get, BiConsumer<SettingsDraft, T> set) {
		return Binding.generic(get.apply(defaults), () -> get.apply(source), value -> set.accept(target, value));
	}
}

package de.madbyte.finisterra.client.screen;

import dev.isxander.yacl3.api.Binding;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Options read the source and write to the target. Both are the saved draft, except while the values are exported (target) or a
 * profile is applied (source).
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

	<T> Binding<T> bind(Function<SettingsDraft, T> get, BiConsumer<SettingsDraft, T> set) {
		return Binding.generic(get.apply(defaults), () -> get.apply(source), value -> set.accept(target, value));
	}
}

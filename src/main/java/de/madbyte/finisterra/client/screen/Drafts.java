package de.madbyte.finisterra.client.screen;

/**
 * The drafts the options work with: they read the saved one and reset to the defaults. Their setters write to the target,
 * which is the saved draft, except while the values set so far are exported.
 */
final class Drafts {
	final SettingsDraft saved;
	final SettingsDraft defaults;
	SettingsDraft target;

	Drafts(SettingsDraft saved, SettingsDraft defaults) {
		this.saved = saved;
		this.defaults = defaults;
		this.target = saved;
	}
}

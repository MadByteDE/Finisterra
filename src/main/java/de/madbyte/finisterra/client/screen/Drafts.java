package de.madbyte.finisterra.client.screen;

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
}

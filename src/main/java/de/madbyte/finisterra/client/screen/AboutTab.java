package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import com.google.common.collect.ImmutableList;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.platform.Platform;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.CustomTabProvider;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.gui.YACLScreen;
//? if >26.3
import dev.isxander.yacl3.gui.tab.TabExt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ImageWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
//? if >26.3
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
//? if <=26.3
/*import net.minecraft.client.gui.components.tabs.Tab;*/
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

//? if >26.3
import org.jspecify.annotations.Nullable;

/**
 * Vanilla widgets in a tab of their own, as YACL's option list does not suit them. The author attribution must stay
 * visible here, worded as in the README and ADDITIONAL-TERMS.md.
 */
record AboutTab(Component name) implements ConfigCategory, CustomTabProvider {
	private static final Identifier LOGO = Finisterra.id("textures/gui/logo.png");
	private static final int LOGO_WIDTH = 192;
	private static final int LOGO_HEIGHT = 61;
	private static final int MAX_TEXT_WIDTH = 320;
	private static final int MUTED = 0xA0A0A0;

	@Override
	public ImmutableList<OptionGroup> groups() {
		return ImmutableList.of();
	}

	@Override
	public Component tooltip() {
		return Component.empty();
	}

	//? if >26.3 {
	@Override
	public TabExt createTab(YACLScreen screen, ScreenRectangle area) {
	//?} else {
	/*@Override
	public Tab createTab(YACLScreen screen, ScreenRectangle area) {
	*///?}
		return new Content(name, Math.min(area.width() - 40, MAX_TEXT_WIDTH));
	}

	//? if >26.3 {
	private static final class Content extends GridLayoutTab implements TabExt {
		private final Component name;
	//?} else {
	/*private static final class Content extends GridLayoutTab {
	*///?}

		Content(Component name, int textWidth) {
			//? if >26.3 {
			this.name = name;
			//?} else {
			/*super(name);
			*///?}
			Font font = Minecraft.getInstance().font;
			GridLayout.RowHelper rows = layout.rowSpacing(6).createRowHelper(1);
			rows.defaultCellSetting().alignHorizontallyCenter();
			rows.addChild(ImageWidget.texture(LOGO_WIDTH, LOGO_HEIGHT, LOGO, LOGO_WIDTH, LOGO_HEIGHT));
			Platform.INSTANCE.modVersion(Finisterra.MOD_ID).ifPresent(version ->
					rows.addChild(new StringWidget(Component.translatable(KEY + "about.version", version).withColor(MUTED), font)));
			rows.addChild(new MultiLineTextWidget(Component.translatable(KEY + "about.attribution"), font).setMaxWidth(textWidth).setCentered(true),
					rows.newCellSettings().alignHorizontallyCenter().paddingTop(8));
			rows.addChild(new StringWidget(Component.translatable(KEY + "about.credits").withColor(MUTED), font),
					rows.newCellSettings().alignHorizontallyCenter().paddingTop(8));
			rows.addChild(new StringWidget(Component.translatable(KEY + "about.license").withColor(MUTED), font),
					rows.newCellSettings().alignHorizontallyCenter().paddingTop(8));
		}
		//? if >26.3 {

		@Override
		public Component getTabTitle() {
			return name;
		}

		@Override
		public @Nullable Tooltip getTooltip() {
			return null;
		}
		//?}
	}
}

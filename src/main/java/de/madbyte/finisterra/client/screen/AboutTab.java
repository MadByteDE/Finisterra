package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import com.google.common.collect.ImmutableList;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.platform.Platform;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.CustomTabProvider;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.gui.YACLScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ImageWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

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

	@Override
	public Tab createTab(YACLScreen screen, ScreenRectangle area) {
		Font font = Minecraft.getInstance().font;
		int textWidth = Math.min(area.width() - 40, MAX_TEXT_WIDTH);
		return new GridLayoutTab(name) {
			{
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
		};
	}
}

package de.madbyte.finisterra.client.screen;

import static de.madbyte.finisterra.client.screen.ScreenOptions.KEY;

import com.google.common.collect.ImmutableList;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.platform.Platform;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.CustomTabProvider;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.gui.YACLScreen;
//? if >=26.3
import dev.isxander.yacl3.gui.tab.TabExt;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ImageWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
//? if <26.3
/*import net.minecraft.client.gui.components.tabs.Tab;*/
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Vanilla widgets in a tab of their own, as YACL's option list does not suit them. The author attribution must stay
 * visible here, worded as in the README and the mod metadata.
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
	public Content createTab(YACLScreen screen, ScreenRectangle area) {
		return new Content(name, Math.min(area.width() - 40, MAX_TEXT_WIDTH));
	}

	/** Not a GridLayoutTab, whose constructor differs between versions; methods without @Override exist only in some. */
	//? if >=26.3 {
	static final class Content implements TabExt {
	//?} else {
	/*static final class Content implements Tab {
	*///?}
		private final GridLayout layout = new GridLayout();
		private final Component name;

		Content(Component name, int textWidth) {
			this.name = name;
			Font font = Minecraft.getInstance().font;
			GridLayout.RowHelper rows = layout.rowSpacing(6).createRowHelper(1);
			rows.defaultCellSetting().alignHorizontallyCenter();
			rows.addChild(ImageWidget.texture(LOGO_WIDTH, LOGO_HEIGHT, LOGO, LOGO_WIDTH, LOGO_HEIGHT));
			Platform.INSTANCE.modVersion(Finisterra.MOD_ID).ifPresent(version ->
					rows.addChild(new StringWidget(Component.translatable(KEY + "about.version", version).withColor(MUTED), font)));
			rows.addChild(new StringWidget(Component.translatable(KEY + "about.author"), font));
			rows.addChild(new MultiLineTextWidget(Component.translatable(KEY + "about.ai_disclosure"), font).setMaxWidth(textWidth).setCentered(true),
					rows.newCellSettings().alignHorizontallyCenter().paddingTop(8));
			rows.addChild(new StringWidget(Component.translatable(KEY + "about.credits").withColor(MUTED), font),
					rows.newCellSettings().alignHorizontallyCenter().paddingTop(8));
			rows.addChild(new StringWidget(Component.translatable(KEY + "about.license").withColor(MUTED), font),
					rows.newCellSettings().alignHorizontallyCenter().paddingTop(8));
		}

		@Override
		public void visitChildren(Consumer<AbstractWidget> consumer) {
			layout.visitWidgets(consumer);
		}

		@Override
		public void doLayout(ScreenRectangle area) {
			layout.arrangeElements();
			FrameLayout.alignInRectangle(layout, area, 0.5F, 1 / 6F);
		}

		public Layout getLayout() {
			return layout;
		}

		public Component getTabTitle() {
			return name;
		}

		public Component getTabExtraNarration() {
			return Component.empty();
		}

		public Tooltip getTooltip() {
			return null;
		}
	}
}

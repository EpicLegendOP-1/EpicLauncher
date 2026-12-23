package com.epicstudios.epiclauncher;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.client.ui.TitlePage;
import com.epicstudios.epiclauncher.platform.Platform;
import com.epicstudios.epiclauncher.ui.AccountScreen;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Puts the light main menu over Minecraft's title screen. Its buttons press the original ones. */
public final class TitleMenu {
	private TitleMenu() {}

	/** The narrator and keyboard control need Minecraft's own buttons, so the menu stays away then. */
	public static boolean light() {
		return Style.LIGHT_TITLE.on() && Minecraft.getInstance().options.narrator().get() == NarratorStatus.OFF;
	}

	public static void open(Minecraft mc, Screen screen, int width, int height) {
		TitlePage page = new TitlePage();
		page.width = width;
		page.height = height;
		Map<String, AbstractWidget> found = new LinkedHashMap<>();
		int other = 0;
		for (AbstractWidget w : Platform.widgets(screen)) {
			if (!(w instanceof AbstractButton) || !w.visible) continue;
			found.put(w.getMessage().getContents() instanceof TranslatableContents t ? t.getKey() : "other" + other++, w);
		}
		big(page, found, "menu.singleplayer", "Singleplayer", "user");
		big(page, found, "menu.playdemo", "Play Demo World", "user");
		big(page, found, "menu.multiplayer", "Multiplayer", "users");
		page.half("Epic Client", "layout-grid", () -> Game.I.show(new EpicMenu(screen)));
		page.half("Epic Rewind", "clapperboard", () -> Game.I.show(new RewindListPage(screen)));
		small(page, found, "menu.options", "Options", "settings");
		small(page, found, "options.language", "Language", "languages");
		small(page, found, "options.accessibility", "Accessibility", "accessibility");
		small(page, found, "menu.online", "Minecraft Realms", "cloud");
		AbstractWidget credits = found.remove("title.credits"), quit = found.remove("menu.quit");
		// buttons other mods added, for example Mod Menu
		for (AbstractWidget w : found.values()) page.small(w.getMessage().getString(), "puzzle", w.active, () -> press(w));
		page.small("Quit game", "power", true, quit == null ? mc::stop : () -> press(quit));
		page.account(mc.getUser().getName(), () -> Platform.setScreen(new AccountScreen(screen)));
		if (credits != null) page.credits(() -> press(credits));
		Platform.decorate(screen, g -> {}, g -> {
			page.mouseX = (float) mc.mouseHandler.getScaledXPos(mc.getWindow());
			page.mouseY = (float) mc.mouseHandler.getScaledYPos(mc.getWindow());
			page.paintForeground(g);
		});
		ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
			page.onClick(e.x(), e.y(), Platform.button(e.button()));
			return false;
		});
	}

	private static void big(TitlePage page, Map<String, AbstractWidget> found, String key, String label, String icon) {
		AbstractWidget w = found.remove(key);
		if (w != null) page.big(label, icon, w.active, () -> press(w));
	}

	private static void small(TitlePage page, Map<String, AbstractWidget> found, String key, String label, String icon) {
		AbstractWidget w = found.remove(key);
		if (w != null) page.small(label, icon, w.active, () -> press(w));
	}

	private static void press(AbstractWidget w) {
		((AbstractButton) w).onPress(new MouseButtonInfo(0, 0));
	}
}

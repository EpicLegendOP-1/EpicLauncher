package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.client.ui.TitlePage;
import com.epicstudios.epiclauncher.lite.Badge;
import com.epicstudios.epiclauncher.lite.TitleButton;
import com.epicstudios.epiclauncher.lite.mc.AccountsScreen;
import com.epicstudios.epiclauncher.lite.mc.DrawImpl;
import com.epicstudios.epiclauncher.lite.mc.Textures;
import com.epicstudios.epiclauncher.platform.Game16;
import com.epicstudios.epiclauncher.platform.GfxImpl;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The light main menu is drawn instead of Minecraft's; its buttons press the original ones. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	@Unique private TitlePage epic$page;

	protected TitleScreenMixin(Component title) { super(title); }

	/** The narrator and keyboard control need Minecraft's own buttons, so the menu stays away then. */
	@Unique
	private static boolean epic$on() { return Style.LIGHT_TITLE.on() && Minecraft.getInstance().options.narratorStatus == NarratorStatus.OFF; }

	@Inject(method = "init", at = @At("RETURN"))
	private void epic$init(CallbackInfo ci) {
		Textures.ensure();
		TitlePage p = epic$page = new TitlePage();
		p.width = width;
		p.height = height;
		Map<String, AbstractWidget> found = new LinkedHashMap<>();
		int other = 0;
		for (AbstractWidget w : buttons) {
			if (!w.visible || !(w instanceof AbstractButton)) continue;
			found.put(w.getMessage() instanceof TranslatableComponent ? ((TranslatableComponent) w.getMessage()).getKey() : "other" + other++, w);
		}
		epic$add(p, found, "menu.singleplayer", "Singleplayer", "user", true);
		epic$add(p, found, "menu.playdemo", "Play Demo World", "user", true);
		epic$add(p, found, "menu.multiplayer", "Multiplayer", "users", true);
		p.half("Epic Client", "layout-grid", () -> Game.I.show(new EpicMenu(this)));
		p.half("Epic Rewind", "clapperboard", () -> Game.I.show(new RewindListPage(this)));
		epic$add(p, found, "menu.options", "Options", "settings", false);
		epic$add(p, found, "narrator.button.language", "Language", "languages", false);
		epic$add(p, found, "narrator.button.accessibility", "Accessibility", "accessibility", false);
		epic$add(p, found, "menu.online", "Minecraft Realms", "cloud", false);
		found.remove("menu.quit");
		// buttons other mods added, for example Mod Menu
		for (AbstractWidget w : found.values()) p.small(w.getMessage().getString(), "puzzle", w.active, ((AbstractButton) w)::onPress);
		p.small("Quit game", "power", true, minecraft::stop);
		p.account(minecraft.getUser().getName(), () -> minecraft.setScreen(new AccountsScreen(this)));
		p.credits(() -> minecraft.setScreen(new WinScreen(false, () -> {})));
	}

	@Unique
	private static void epic$add(TitlePage p, Map<String, AbstractWidget> found, String key, String label, String icon, boolean big) {
		AbstractWidget w = found.remove(key);
		if (w == null) return;
		if (big) p.big(label, icon, w.active, ((AbstractButton) w)::onPress);
		else p.small(label, icon, w.active, ((AbstractButton) w)::onPress);
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$light(PoseStack pose, int mx, int my, float delta, CallbackInfo ci) {
		if (!epic$on()) return;
		epic$page.mouseX = Game16.mouseX();
		epic$page.mouseY = Game16.mouseY();
		GfxImpl g = new GfxImpl();
		epic$page.paintForeground(g);
		g.end();
		ci.cancel();
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void epic$render(PoseStack pose, int mx, int my, float delta, CallbackInfo ci) {
		Textures.ensureWidgets();
		DrawImpl g = new DrawImpl(pose);
		Badge.title(g);
		TitleButton.paint(g, minecraft.getUser().getName(), mx, my);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void epic$click(double mx, double my, int button, CallbackInfoReturnable<Boolean> cir) {
		if (epic$on()) {
			epic$page.onClick(mx, my, button);
			cir.setReturnValue(true);
		} else if (button == 0 && TitleButton.hit(new DrawImpl(null), minecraft.getUser().getName(), (int) mx, (int) my)) {
			minecraft.setScreen(new AccountsScreen(this));
			cir.setReturnValue(true);
		}
	}
}

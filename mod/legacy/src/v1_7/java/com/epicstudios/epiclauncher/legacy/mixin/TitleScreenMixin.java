package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.client.ui.TitlePage;
import com.epicstudios.epiclauncher.legacy.AccountsScreen;
import com.epicstudios.epiclauncher.legacy.DrawImpl;
import com.epicstudios.epiclauncher.legacy.GfxImpl;
import com.epicstudios.epiclauncher.legacy.Textures;
import com.epicstudios.epiclauncher.lite.Badge;
import com.epicstudios.epiclauncher.lite.TitleButton;
import java.util.List;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light main menu is drawn instead of Minecraft's; its buttons press the original ones. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	@Unique private TitlePage epic$page;

	@Shadow protected abstract void buttonClicked(ButtonWidget b);

	@Inject(method = "init()V", at = @At("RETURN"))
	private void epic$init(CallbackInfo ci) {
		Textures.ensure();
		TitlePage p = epic$page = new TitlePage();
		p.width = width;
		p.height = height;
		for (int id : new int[] {1, 11, 2}) epic$add(p, id);
		p.half("Epic Client", "layout-grid", () -> Game.I.show(new EpicMenu(this)));
		if (Rewind.I != null) p.half("Epic Rewind", "clapperboard", () -> Game.I.show(new RewindListPage(this)));
		else p.half("Accounts", "users", () -> client.setScreen(new AccountsScreen(this)));
		for (int id : new int[] {0, 5, 14}) epic$add(p, id);
		// buttons other mods added
		for (ButtonWidget b : (List<ButtonWidget>) buttons) if (b.visible && " 0 1 2 4 5 11 14 ".indexOf(" " + b.id + " ") < 0) p.small(b.message, "puzzle", b.active, () -> buttonClicked(b));
		p.small("Quit game", "power", true, () -> client.scheduleStop());
		p.account(client.getSession().getUsername(), () -> client.setScreen(new AccountsScreen(this)));
		p.credits(() -> {});
	}

	@Unique
	private void epic$add(TitlePage p, int id) {
		for (ButtonWidget b : (List<ButtonWidget>) buttons) {
			if (b.id != id || !b.visible) continue;
			Runnable press = () -> buttonClicked(b);
			if (id == 1) p.big("Singleplayer", "user", b.active, press);
			else if (id == 11) p.big("Play Demo World", "user", b.active, press);
			else if (id == 2) p.big("Multiplayer", "users", b.active, press);
			else if (id == 0) p.small("Options", "settings", b.active, press);
			else if (id == 5) p.small("Language", "languages", b.active, press);
			else p.small("Minecraft Realms", "cloud", b.active, press);
		}
	}

	@Inject(method = "render(IIF)V", at = @At("HEAD"), cancellable = true)
	private void epic$light(int mx, int my, float delta, CallbackInfo ci) {
		if (!Style.LIGHT_TITLE.on()) return;
		epic$page.mouseX = mx;
		epic$page.mouseY = my;
		GfxImpl g = new GfxImpl();
		epic$page.paintForeground(g);
		g.end();
		ci.cancel();
	}

	@Inject(method = "render(IIF)V", at = @At("TAIL"))
	private void epic$render(int mx, int my, float delta, CallbackInfo ci) {
		DrawImpl g = new DrawImpl(width, height);
		Badge.title(g);
		TitleButton.paint(g, client.getSession().getUsername(), mx, my);
	}

	@Inject(method = "mouseClicked(III)V", at = @At("HEAD"), cancellable = true)
	private void epic$click(int mx, int my, int button, CallbackInfo ci) {
		if (Style.LIGHT_TITLE.on()) {
			epic$page.onClick(mx, my, button);
			ci.cancel();
		} else if (button == 0 && TitleButton.hit(new DrawImpl(width, height), client.getSession().getUsername(), mx, my)) {
			client.setScreen(new AccountsScreen(this));
			ci.cancel();
		}
	}
}

package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.AccountsScreen;
import com.epicstudios.epiclauncher.legacy.DrawImpl;
import com.epicstudios.epiclauncher.lite.Badge;
import com.epicstudios.epiclauncher.lite.TitleButton;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	@Inject(method = "init()V", at = @At("HEAD"))
	private void epic$init(CallbackInfo ci) {
		com.epicstudios.epiclauncher.legacy.Textures.ensure();
	}

	@Inject(method = "render(IIF)V", at = @At("TAIL"))
	private void epic$render(int mx, int my, float delta, CallbackInfo ci) {
		DrawImpl g = new DrawImpl(width, height);
		Badge.title(g);
		TitleButton.paint(g, MinecraftClient.getInstance().getSession().getUsername(), mx, my);
	}

	@Inject(method = "mouseClicked(III)V", at = @At("HEAD"), cancellable = true)
	private void epic$click(int mx, int my, int button, CallbackInfo ci) {
		if (button == 0 && TitleButton.hit(new DrawImpl(width, height), MinecraftClient.getInstance().getSession().getUsername(), mx, my)) {
			MinecraftClient.getInstance().setScreen(new AccountsScreen((Screen) (Object) this));
			ci.cancel();
		}
	}
}

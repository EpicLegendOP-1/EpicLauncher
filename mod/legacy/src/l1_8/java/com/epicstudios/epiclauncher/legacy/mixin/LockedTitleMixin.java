package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.lite.LockNotice;
import com.epicstudios.epiclauncher.legacy.DrawImpl;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only applied when another launcher started the game (see LockPlugin): offers the download. */
@Mixin(TitleScreen.class)
public abstract class LockedTitleMixin extends Screen {
	@Inject(method = "render(IIF)V", at = @At("TAIL"))
	private void epic$render(int mx, int my, float delta, CallbackInfo ci) {
		LockNotice.paint(new DrawImpl(width, height), mx, my);
	}

	@Inject(method = "mouseClicked(III)V", at = @At("HEAD"), cancellable = true)
	private void epic$click(int mx, int my, int button, CallbackInfo ci) {
		if (LockNotice.click(new DrawImpl(width, height), mx, my, button)) ci.cancel();
	}
}

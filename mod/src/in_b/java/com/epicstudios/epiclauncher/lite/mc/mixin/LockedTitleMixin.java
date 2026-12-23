package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.epicstudios.epiclauncher.lite.LockNotice;
import com.epicstudios.epiclauncher.lite.mc.DrawImpl;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only applied when another launcher started the game (see LockPlugin): offers the download. */
@Mixin(TitleScreen.class)
public abstract class LockedTitleMixin extends Screen {
	protected LockedTitleMixin(Component title) { super(title); }

	@Inject(method = "render", at = @At("TAIL"))
	private void epic$render(GuiGraphics g, int mx, int my, float delta, CallbackInfo ci) {
		LockNotice.paint(new DrawImpl(g), mx, my);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void epic$click(MouseButtonEvent e, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (LockNotice.click(new DrawImpl(null), e.x(), e.y(), e.button())) cir.setReturnValue(true);
	}
}

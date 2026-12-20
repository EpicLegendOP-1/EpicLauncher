package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.epicstudios.epiclauncher.lite.Badge;
import com.epicstudios.epiclauncher.lite.TitleButton;
import com.epicstudios.epiclauncher.lite.mc.AccountsScreen;
import com.epicstudios.epiclauncher.lite.mc.DrawImpl;
import com.epicstudios.epiclauncher.lite.mc.Textures;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	protected TitleScreenMixin(Component title) { super(title); }

	@Inject(method = "init", at = @At("HEAD"))
	private void epic$init(CallbackInfo ci) { Textures.ensure(); }

	@Inject(method = "render", at = @At("TAIL"))
	private void epic$render(GuiGraphics pose, int mx, int my, float delta, CallbackInfo ci) {
		Textures.ensureWidgets();
		DrawImpl g = new DrawImpl(pose);
		Badge.title(g);
		TitleButton.paint(g, Minecraft.getInstance().getUser().getName(), mx, my);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void epic$click(net.minecraft.client.input.MouseButtonEvent e, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (e.button() == 0 && TitleButton.hit(new DrawImpl(null), Minecraft.getInstance().getUser().getName(), (int) e.x(), (int) e.y())) {
			Minecraft.getInstance().setScreen(new AccountsScreen((Screen) (Object) this));
			cir.setReturnValue(true);
		}
	}
}

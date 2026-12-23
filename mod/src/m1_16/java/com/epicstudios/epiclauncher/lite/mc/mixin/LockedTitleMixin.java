package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.epicstudios.epiclauncher.lite.LockNotice;
import com.epicstudios.epiclauncher.lite.mc.DrawImpl;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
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
	private void epic$render(PoseStack pose, int mx, int my, float delta, CallbackInfo ci) {
		LockNotice.paint(new DrawImpl(pose), mx, my);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void epic$click(double mx, double my, int button, CallbackInfoReturnable<Boolean> cir) {
		if (LockNotice.click(new DrawImpl(null), mx, my, button)) cir.setReturnValue(true);
	}
}

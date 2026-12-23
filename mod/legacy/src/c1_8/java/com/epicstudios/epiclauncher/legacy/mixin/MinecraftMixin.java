package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftMixin {
	@Shadow public Screen currentScreen;

	@Inject(method = "tick", at = @At("TAIL"))
	private void epic$tick(CallbackInfo ci) {
		EpicClient.tick();
	}

	/** Scrolling while zoomed changes the zoom, not the held item. */
	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
	private int epic$scroll() {
		int d = Mouse.getEventDWheel();
		return d != 0 && currentScreen == null && Modules.ZOOM.scrolled(d) ? 0 : d;
	}

	@Inject(method = "getMaxFramerate", at = @At("RETURN"), cancellable = true)
	private void epic$limit(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(Modules.fpsLimit(cir.getReturnValue()));
	}
}

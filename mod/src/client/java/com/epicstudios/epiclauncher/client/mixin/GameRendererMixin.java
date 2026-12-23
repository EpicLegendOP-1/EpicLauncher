package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.platform.Blur;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void epic$hurtCam(CallbackInfo ci) {
		if (Modules.HURT_CAM.enabled()) ci.cancel();
	}

	/** While a video is exported the window only shows the progress; leaving out the world makes it faster. */
	@ModifyVariable(method = {"extract(Lnet/minecraft/client/DeltaTracker;Z)V", "render(Lnet/minecraft/client/DeltaTracker;Z)V"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean epic$skipWorld(boolean world) {
		return world && !Exporter.skipsWorld();
	}

	/** The world is finished here and the HUD is not drawn yet, so only the world gets blurred. */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render", ordinal = 0))
	private void epic$blur(CallbackInfo ci) {
		Modules.MOTION_BLUR.safely(Blur::draw);
	}
}

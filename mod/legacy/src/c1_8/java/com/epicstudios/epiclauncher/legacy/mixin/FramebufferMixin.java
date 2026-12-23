package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the game draw into the window itself: the picture isn't copied there at the end of every frame. */
@Mixin(Framebuffer.class)
public abstract class FramebufferMixin {
	@Shadow public int viewportWidth, viewportHeight;

	@Shadow public abstract void unbind();

	@Unique
	private boolean epic$skip() { return Speed.direct && (Object) this == MinecraftClient.getInstance().getFramebuffer(); }

	@Inject(method = "bind", at = @At("HEAD"), cancellable = true)
	private void epic$window(boolean viewport, CallbackInfo ci) {
		if (!epic$skip()) return;
		unbind();
		if (viewport) GlStateManager.viewport(0, 0, viewportWidth, viewportHeight);
		ci.cancel();
	}

	@Inject(method = "drawInternal", at = @At("HEAD"), cancellable = true)
	private void epic$noCopy(int width, int height, boolean solid, CallbackInfo ci) {
		if (epic$skip()) ci.cancel();
	}
}

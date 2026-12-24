package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.Session;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See Session.clicking. */
@Mixin(ClientPlayerInteractionManager.class)
public class ClickSoundMixin {
	@Inject(method = {"attackBlock", "updateBlockBreakingProgress", "method_13842"}, at = @At("HEAD"))
	private void epic$clicks(CallbackInfoReturnable<?> cir) {
		Session.clicking(true);
	}

	@Inject(method = {"attackBlock", "updateBlockBreakingProgress", "method_13842"}, at = @At("RETURN"))
	private void epic$clicksDone(CallbackInfoReturnable<?> cir) {
		Session.clicking(false);
	}
}

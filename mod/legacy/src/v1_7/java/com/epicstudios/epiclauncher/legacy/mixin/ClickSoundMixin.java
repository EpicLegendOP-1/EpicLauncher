package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.Session;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See Session.clicking. */
@Mixin(ClientPlayerInteractionManager.class)
public class ClickSoundMixin {
	@Inject(method = {"method_1235", "method_1239"}, at = @At("HEAD"))
	private void epic$clicks(CallbackInfo ci) {
		Session.clicking(true);
	}

	@Inject(method = {"method_1235", "method_1239"}, at = @At("RETURN"))
	private void epic$clicksDone(CallbackInfo ci) {
		Session.clicking(false);
	}
}

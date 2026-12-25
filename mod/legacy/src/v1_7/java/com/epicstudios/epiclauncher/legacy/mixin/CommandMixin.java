package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.AdminMessages;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "/admin text" goes to Epic Studios, not to the server. */
@Mixin(ClientPlayerEntity.class)
public class CommandMixin {
	@Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
	private void epic$admin(String text, CallbackInfo ci) {
		if (text.startsWith("/") && AdminMessages.command(text)) ci.cancel();
	}
}

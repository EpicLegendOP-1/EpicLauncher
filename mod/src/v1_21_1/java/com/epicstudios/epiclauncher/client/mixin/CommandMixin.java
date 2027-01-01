package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.AdminMessages;
import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "/admin text" goes to Epic Studios, not to the server. */
@Mixin(ClientPacketListener.class)
public class CommandMixin {
	@Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
	private void epic$admin(String command, CallbackInfo ci) {
		if (AdminMessages.command(command)) ci.cancel();
	}

	/** A click on a command in the chat. */
	@Inject(method = "sendUnsignedCommand", at = @At("HEAD"), cancellable = true)
	private void epic$click(String command, CallbackInfoReturnable<Boolean> ci) {
		if (Modules.SCREENSHOTS.command(command)) ci.setReturnValue(true);
	}
}

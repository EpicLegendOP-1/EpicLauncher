package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.AdminMessages;
import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "/admin text" goes to Epic Studios, not to the server. */
@Mixin(ClientPacketListener.class)
public class CommandMixin {
	@Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
	private void epic$admin(String command, CallbackInfo ci) {
		if (AdminMessages.command(command)) ci.cancel();
	}

	/** A click on a command in the chat. */
	@Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
	private void epic$click(String command, Screen after, CallbackInfo ci) {
		if (Modules.SCREENSHOTS.command(command)) ci.cancel();
	}
}

package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.AdminMessages;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
	/** "/admin text" goes to Epic Studios, not to the server. */
	@Inject(method = "chat", at = @At("HEAD"), cancellable = true)
	private void epic$admin(String text, CallbackInfo ci) {
		if (text.startsWith("/") && AdminMessages.command(text)) ci.cancel();
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void epic$replayStart(CallbackInfo ci) {
		Replay r = Replay.active();
		if (r != null) r.beforePlayerTick((LocalPlayer) (Object) this);
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void epic$replayEnd(CallbackInfo ci) {
		Replay r = Replay.active();
		if (r != null) r.afterPlayerTick((LocalPlayer) (Object) this);
	}
}

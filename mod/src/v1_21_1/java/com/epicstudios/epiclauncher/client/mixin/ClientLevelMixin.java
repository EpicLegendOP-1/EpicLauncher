package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Recorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
	/** Breaking a block makes its particles here only; the server doesn't send them back. */
	@Inject(method = "levelEvent", at = @At("HEAD"))
	private void epic$record(Player source, int type, BlockPos pos, int data, CallbackInfo ci) {
		if (source != null && source == Minecraft.getInstance().player) Recorder.localEvent(type, pos, data);
	}

	@Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
	private void epic$ambient(CallbackInfo ci) {
		if (Modules.BOOST.enabled() && Modules.BOOST.ambient.on()) ci.cancel();
	}
}

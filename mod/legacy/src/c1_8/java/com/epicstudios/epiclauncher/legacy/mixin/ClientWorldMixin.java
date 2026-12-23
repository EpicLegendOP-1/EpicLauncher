package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {
	@Inject(method = "spawnRandomParticles", at = @At("HEAD"), cancellable = true)
	private void epic$ambient(int x, int y, int z, CallbackInfo ci) {
		if (Modules.BOOST.enabled() && Modules.BOOST.ambient.on()) ci.cancel();
	}
}

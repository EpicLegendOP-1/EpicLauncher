package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public class FovMixin {
	/** How much sprinting, speed and bows change the field of view. */
	@Inject(method = "method_1305", at = @At("RETURN"), cancellable = true)
	private void epic$fov(CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(Modules.FOV.modifier(cir.getReturnValue()));
	}
}

package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Capes. */
@Mixin(AbstractClientPlayer.class)
public class CapeMixin {
	@Inject(method = {"getCloakTextureLocation", "getElytraTextureLocation"}, at = @At("HEAD"), cancellable = true)
	private void epic$cape(CallbackInfoReturnable<ResourceLocation> ci) {
		Object cape = Modules.CAPES.on(((AbstractClientPlayer) (Object) this).getUUID());
		if (cape != null) ci.setReturnValue((ResourceLocation) cape);
	}
}

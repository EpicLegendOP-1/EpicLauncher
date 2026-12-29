package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.platform.Capes;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Capes. */
@Mixin(AbstractClientPlayer.class)
public class CapeMixin {
	@Unique private PlayerSkin epic$skin;

	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void epic$cape(CallbackInfoReturnable<PlayerSkin> ci) {
		PlayerSkin real = ci.getReturnValue(), skin = Capes.on(((AbstractClientPlayer) (Object) this).getUUID(), real, epic$skin);
		if (skin == real) return;
		epic$skin = skin;
		ci.setReturnValue(skin);
	}
}

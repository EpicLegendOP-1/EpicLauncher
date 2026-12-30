package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Capes. The names of these versions are the wrong way round: getSkinId is the cape and getCapeId the skin. */
@Mixin(AbstractClientPlayerEntity.class)
public class CapeMixin {
	@Inject(method = "getSkinId()Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
	private void epic$cape(CallbackInfoReturnable<Identifier> ci) {
		Object cape = Modules.CAPES.on(((AbstractClientPlayerEntity) (Object) this).getUuid());
		if (cape != null) ci.setReturnValue((Identifier) cape);
	}
}

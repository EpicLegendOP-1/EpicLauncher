package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Capes. The names of 1.7.10 are the wrong way round: getSkinId is the cape and getCapeId the skin. */
@Mixin(AbstractClientPlayerEntity.class)
public class CapeMixin {
	@Inject(method = "getSkinId()Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
	private void epic$cape(CallbackInfoReturnable<Identifier> ci) {
		Object cape = epic$worn();
		if (cape != null) ci.setReturnValue((Identifier) cape);
	}

	@Inject(method = "canRenderCapeTexture", at = @At("HEAD"), cancellable = true)
	private void epic$has(CallbackInfoReturnable<Boolean> ci) {
		if (epic$worn() != null) ci.setReturnValue(true);
	}

	@Unique private Object epic$worn() { return Modules.CAPES.on(((AbstractClientPlayerEntity) (Object) this).getUuid()); }
}

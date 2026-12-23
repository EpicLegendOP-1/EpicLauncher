package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The replayed player moves like it was recorded. */
@Mixin(ClientPlayerEntity.class)
public class PlayerMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void epic$before(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.beforePlayerTick((ClientPlayerEntity) (Object) this);
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void epic$after(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.afterPlayerTick((ClientPlayerEntity) (Object) this);
	}
}
